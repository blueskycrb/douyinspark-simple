package com.tiantong.spark.host.bridge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.widget.Toast
import com.tiantong.spark.core.HostRuntime
import com.tiantong.spark.core.ModLog
import com.tiantong.spark.host.account.AccountBridge
import com.tiantong.spark.app.config.BuiltinTemplates
import com.tiantong.spark.app.config.model.ConversationSnapshot
import com.tiantong.spark.app.config.SparkConfig
import com.tiantong.spark.app.config.ConfigClient
import com.tiantong.spark.host.im.AvatarCache
import com.tiantong.spark.host.im.EmojiImageCache
import com.tiantong.spark.app.provider.ConfigContract
import com.tiantong.spark.app.script.EmptyResultException
import com.tiantong.spark.app.script.SparkScriptEngine
import com.tiantong.spark.host.im.ImBridge
import com.tiantong.spark.app.config.BuiltinEmojiCatalog
import com.tiantong.spark.host.im.HostEmojiCatalog
import com.tiantong.spark.host.im.ImMsgBridge
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.javascript.Function
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import com.tiantong.spark.app.config.model.SandboxVar
import com.tiantong.spark.app.script.TemplateVarPrelude
import com.tiantong.spark.core.DouToastHelper

internal fun sendNowAndNotify(
    context: Context,
    targets: List<String>,
    toast: Boolean = false,
) {
    wakeModule(context)
    val summary = runRenew(context, respectEnabled = false, only = targets.toSet(), ignoreSentToday = true)

    pushSnapshotToModule(context, attempts = 2, syncMedia = true)
    val line =
        if (summary.optBoolean("ok")) {
            val sent = summary.optJSONArray("sent")
            val skipped = summary.optJSONArray("skipped")
            val failed = summary.optJSONArray("failed")
            "手动发送：已发 ${sent?.length() ?: 0} / 跳过 ${skipped?.length() ?: 0} / 失败 ${failed?.length() ?: 0}" +
                detailOf(sent, "已发") + detailOf(skipped, "跳过") + detailOf(failed, "失败")
        } else {
            "手动发送未执行：${summary.optString("error")}"
        }
    HostTrace.add(context, line)
    ModLog.i(line)
    if (toast) {
        val brief = line.lineSequence().first()
        runCatching { Toast.makeText(context, brief, Toast.LENGTH_LONG).show() }
    }
    runCatching {
        context.sendBroadcast(
            Intent(ConfigContract.ACTION_SEND_DONE).putExtra(ConfigContract.EXTRA_SUMMARY, line),
        )
    }.onFailure { ModLog.e("发送结果广播失败", it) }
}

fun manualSendInPlace(context: Context) {
    Thread({ sendNowAndNotify(context, emptyList(), toast = true) }, "spark-send-now")
        .apply { isDaemon = true }
        .start()
}

internal fun detailOf(
    items: JSONArray?,
    label: String,
): String {
    if (items == null || items.length() == 0) return ""
    val names =
        (0 until items.length()).mapNotNull { index ->
            val item = items.optJSONObject(index) ?: return@mapNotNull null
            val name = item.optString("name").ifBlank { item.optString("conversationId").takeLast(6) }
            val reason = item.optString("reason").ifBlank { item.optString("error") }
            if (reason.isBlank()) name else "$name（$reason）"
        }
    return if (names.isEmpty()) "" else "\n$label：" + names.joinToString("、")
}

internal val renewRunning = java.util.concurrent.atomic.AtomicBoolean(false)

private const val WAIT_FOR_PREVIOUS_MS = 120_000L

private const val QUEUE_POLL_MS = 200L

fun runRenew(
    context: Context,
    respectEnabled: Boolean,
    only: Set<String> = emptySet(),
    ignoreSentToday: Boolean = false,
    repeatCount: Int = 1,
): JSONObject {

    val waitUntil = System.currentTimeMillis() + WAIT_FOR_PREVIOUS_MS
    while (!renewRunning.compareAndSet(false, true)) {
        if (System.currentTimeMillis() >= waitUntil) return error("上一轮还在发送，请稍候再试")
        runCatching { Thread.sleep(QUEUE_POLL_MS) }
    }
    return try {
        runRenewLocked(context, respectEnabled, only, ignoreSentToday, repeatCount)
    } finally {
        renewRunning.set(false)
    }
}

internal fun runRenewLocked(
    context: Context,
    respectEnabled: Boolean,
    only: Set<String> = emptySet(),
    ignoreSentToday: Boolean = false,
    repeatCount: Int = 1,
): JSONObject {
    val config = ConfigClient.read(context) ?: return error("配置读取失败（模块未安装或未启用）")
    if (respectEnabled && !config.enabled) return error("总开关未开启")
    if (AccountBridge.getCurrentUserId().isNullOrBlank()) return error("未登录")

    val conversations = loadConversationsStable() ?: return error("会话列表获取失败（IM 未初始化或链路变动）")
    if (conversations.length() == 0) return error("会话列表还没加载完（0 条），稍后再试")
    HostTrace.add(context, "续火花读取会话：${conversations.length()} 条（稳定窗口内）")
    val today = dayKey(Date())

    val sentDaysNow = config.sentDays.toMutableMap()
    val pendingMarkSent = mutableListOf<String>()

    val sent = JSONArray()
    val skipped = JSONArray()
    val failed = JSONArray()

    val chosen: Set<String> =
        if (only.isNotEmpty()) only
        else config.forcedRenew - config.forcedSkip

    val candidates = mutableListOf<JSONObject>()
    for (index in 0 until conversations.length()) {
        val conversation = conversations.optJSONObject(index) ?: continue
        val conversationId = conversation.optString("conversationId")
        if (conversationId.isEmpty()) continue
        if (conversationId !in chosen) continue
        candidates += conversation
    }

    if (chosen.isEmpty()) {
        val hint = "（每日续火花：还没选好友，去主页把要发的好友开关打开）"
        HostTrace.add(context, hint)
        com.tiantong.spark.core.DouToastHelper.show(context, hint)
        return JSONObject()
            .put("ok", true)
            .put("today", today)
            .put("sent", sent)
            .put("skipped", skipped)
            .put("failed", failed)
    }

    HostTrace.add(context, "待发 ${candidates.size} 个")
    if (candidates.isEmpty()) {
        val sentTodayCount = config.sentDays.count { it.value == today }
        val hint =
            if (sentTodayCount > 0) {
                "（今日已完成：已发 $sentTodayCount 个）"
            } else {
                "（今天没有需要续火花的会话）"
            }
        com.tiantong.spark.core.DouToastHelper.show(context, hint)
        return JSONObject()
            .put("ok", true)
            .put("today", today)
            .put("sent", sent)
            .put("skipped", skipped)
            .put("failed", failed)
    }

    val dailyText = config.dailyMessage.trim().ifBlank { "续火花～" }
    val toSend = candidates.count { config.sentDays[it.optString("conversationId")] != today }
    HostTrace.add(context, "选中好友 ${chosen.size} 个，待发 $toSend 个（文案：${dailyText.take(24)}）")

    val sentThisRun = mutableSetOf<String>()
    val sendTimeoutSec = config.renewRules.sendTimeoutSec.coerceIn(3, 120)
    for (conversation in candidates) {
        val conversationId = conversation.optString("conversationId")
        if (!sentThisRun.add(conversationId)) continue

        val alreadySentToday = !ignoreSentToday && sentDaysNow[conversationId] == today
        if (alreadySentToday) {
            skipped.put(
                JSONObject().put("conversationId", conversationId)
                    .put("name", displayName(conversation)).put("reason", "今日已发"),
            )
            continue
        }

        val name = displayName(conversation)
        val outcome =
            runCatching {
                JSONObject(ImMsgBridge.sendTextJson(conversationId, dailyText, 0L, "", sendTimeoutSec))
            }.getOrNull()
        val success = outcome != null && outcome.optBoolean("ok")
        if (success) {
            sentDaysNow[conversationId] = today
            pendingMarkSent += conversationId
            if (pendingMarkSent.size >= MARK_SENT_BATCH) flushMarkSent(context, pendingMarkSent, today)
            sent.put(
                JSONObject().put("conversationId", conversationId).put("name", name)
                    .put("text", dailyText).put("msgId", outcome?.optLong("msgId") ?: 0L),
            )
        } else {
            failed.put(
                JSONObject().put("conversationId", conversationId).put("name", name)
                    .put("error", outcome?.optString("error").orEmpty().ifBlank { "发送失败" }),
            )
        }
    }

    flushMarkSent(context, pendingMarkSent, today)
    val skippedCount = skipped.length()
    val sentCount = sent.length()
    val failedCount = failed.length()

    val summary =
        when {
            sentCount > 0 ->
                "（每日续火花：已发 $sentCount 个" +
                    (if (skippedCount > 0) "，今日已发跳过 $skippedCount 个" else "") +
                    (if (failedCount > 0) "，失败 $failedCount 个" else "") + "）"
            failedCount > 0 -> "（每日续火花：$failedCount 个发送失败）"
            skippedCount > 0 -> "（每日续火花：今天 $skippedCount 个都已发过）"
            else -> "（每日续火花：没有待发好友）"
        }
    HostTrace.add(context, summary)
    com.tiantong.spark.core.DouToastHelper.show(context, summary)

    return JSONObject()
        .put("ok", true)
        .put("today", today)
        .put("sent", sent)
        .put("skipped", skipped)
        .put("failed", failed)
}

private const val MARK_SENT_BATCH = 8

private fun flushMarkSent(
    context: Context,
    pending: MutableList<String>,
    day: String,
) {
    if (pending.isEmpty()) return
    ConfigClient.markSentBatch(context, pending.toList(), day)
    pending.clear()
}


