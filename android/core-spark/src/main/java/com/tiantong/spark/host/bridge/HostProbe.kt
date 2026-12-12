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

internal fun wakeModule(context: Context) {
    ConfigClient.touchHost(context, System.currentTimeMillis())
    runCatching {
        context.sendBroadcast(
            Intent(ConfigContract.ACTION_WAKE)
                .setPackage(ModuleIdentity.packageName)
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES),
        )
    }.onFailure { ModLog.e("唤醒模块进程失败", it) }
    Thread.sleep(WAKE_WAIT_MS)
    if (ConfigClient.read(context) != null) return

    if (!isModuleStopped(context)) {
        ModLog.w("模块配置不可读：模块 App 仍在运行，只是这一轮没读到")
        return
    }
    ModLog.w("模块 App 处于停用状态，配置不可读")
    val today = dayKey(Date())

    if (lastRunDay(context) == today) return
    hintModuleStoppedOncePerDay(context, today)
}

internal fun isModuleStopped(context: Context): Boolean =
    runCatching {
        val flags = context.packageManager.getApplicationInfo(ModuleIdentity.packageName, 0).flags
        (flags and android.content.pm.ApplicationInfo.FLAG_STOPPED) != 0
    }.getOrDefault(false)

private fun stoppedHintDayFile(context: Context) = java.io.File(context.filesDir, "spark_module_stopped_hint_day")

internal fun hintModuleStoppedOncePerDay(
    context: Context,
    today: String,
) {
    val file = stoppedHintDayFile(context)
    if (runCatching { file.readText().trim() }.getOrDefault("") == today) return
    runCatching { file.writeText(today) }
    com.tiantong.spark.core.DouToastHelper.show(
        context,
        "（抖音续火花cc：模块 App 被系统停用，请打开一次）",
    )
}

fun scheduleOnAppStart() {
    val context = HostRuntime.context ?: return

    if (!shouldCheckNow(context)) {
        ModLog.i("当前不满足检查条件，本次不检查")
        return
    }
    Thread(
        {
            wakeModule(context)
            HostTrace.start(context, "已安排：探测 IM 就绪，就绪即发送")
            runCatching {
                Thread.sleep(START_DELAY_MS)

                var attempt = 0

                var outcome = refreshSnapshot(context, light = true)
                while (!outcome.ok) {
                    attempt++

                    if (attempt % 4 == 0) {
                        HostTrace.add(context, "第 $attempt 次探测未就绪：${outcome.detail}")
                    }
                    if (attempt >= MAX_ATTEMPTS) {
                        HostTrace.add(context, "探测 $MAX_ATTEMPTS 次仍未就绪，本次跳过")
                        ModLog.i("会话列表未就绪，本次不续火花")

                        com.tiantong.spark.core.DouToastHelper.show(
                            context,
                            "（抖音续火花cc：IM 未就绪，本次已跳过）",
                        )
                        return@runCatching
                    }
                    Thread.sleep(RETRY_DELAY_MS)
                    outcome = refreshSnapshot(context, light = true)
                }
                HostTrace.add(context, "IM 已就绪（探测 $attempt 次），快照已写入")

                refreshSnapshot(context)
                val summary = runRenew(context, respectEnabled = true)
                if (summary.optBoolean("ok")) {
                    markRunDay(context, dayKey(Date()))
                    val line =
                        "续火花结果：已发 ${summary.optJSONArray("sent")?.length() ?: 0} / " +
                            "跳过 ${summary.optJSONArray("skipped")?.length() ?: 0} / " +
                            "失败 ${summary.optJSONArray("failed")?.length() ?: 0}"
                    HostTrace.add(context, line)
                    ModLog.i(line)
                } else {
                    val reason = summary.optString("error").ifBlank { "未知原因" }
                    HostTrace.add(context, "续火花未执行：$reason")
                    ModLog.i("自动续火花未执行：$reason")
                    com.tiantong.spark.core.DouToastHelper.show(context, "（抖音续火花cc：$reason）")
                }
            }.onFailure {
                HostTrace.add(context, "执行异常：${it.message ?: it.toString()}")
                ModLog.e("自动续火花执行异常", it)
                com.tiantong.spark.core.DouToastHelper.show(context, "（抖音续火花cc：执行异常）")
            }
        },
        "spark-renew",
    ).apply { isDaemon = true }.start()
}

private fun runRetryRound(context: Context) {
    Thread(
        {
            wakeModule(context)
            HostTrace.start(context, "补发轮：探测 IM 就绪，就绪即补发")
            runCatching {
                Thread.sleep(START_DELAY_MS)
                var attempt = 0
                var outcome = refreshSnapshot(context, light = true)
                while (!outcome.ok) {
                    attempt++
                    if (attempt >= MAX_ATTEMPTS) {
                        HostTrace.add(context, "补发：探测 $MAX_ATTEMPTS 次仍未就绪，本次跳过")
                        com.tiantong.spark.core.DouToastHelper.show(context, "（续火花补发：IM 未就绪，本次跳过）")
                        return@runCatching
                    }
                    Thread.sleep(RETRY_DELAY_MS)
                    outcome = refreshSnapshot(context, light = true)
                }
                refreshSnapshot(context)
                val cfg = ConfigClient.read(context) ?: return@runCatching
                val ids = pendingRetryIds(cfg)

                runCatching { ConfigClient.write(context, cfg.copy(retryPending = false)) }
                if (ids.isEmpty()) {
                    HostTrace.add(context, "补发：没有仍未点亮的会话，跳过")
                } else {
                    val summary =
                        runRenew(
                            context,
                            respectEnabled = true,
                            only = ids,
                            ignoreSentToday = true,
                            repeatCount = cfg.retryRepeatCount.coerceAtLeast(1),
                        )
                    val line =
                        "补发结果：已发 ${summary.optJSONArray("sent")?.length() ?: 0} / " +
                            "跳过 ${summary.optJSONArray("skipped")?.length() ?: 0} / " +
                            "失败 ${summary.optJSONArray("failed")?.length() ?: 0}"
                    HostTrace.add(context, line)
                    ModLog.i(line)
                }

                markRunDay(context, dayKey(Date()))
            }.onFailure {
                HostTrace.add(context, "补发异常：${it.message ?: it.toString()}")
                ModLog.e("补发轮执行异常", it)
            }
        },
        "spark-retry",
    ).apply { isDaemon = true }.start()
}

private fun pendingRetryIds(config: SparkConfig): Set<String> {
    val today = dayKey(Date())
    val result = LinkedHashSet<String>()
    config.snapshots.forEach { snapshot ->
        val sentToday = config.sentDays[snapshot.conversationId] == today
        if (sentToday && snapshot.state in 2..3) result.add(snapshot.conversationId)
    }
    return result
}
