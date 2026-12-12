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

val DEFAULT_SCRIPT: String get() = BuiltinTemplates.GREETING.body

private val watcherHandler = android.os.Handler(android.os.Looper.getMainLooper())

private val visibleActivities = java.util.concurrent.atomic.AtomicInteger(0)

private val watcherInstalled = java.util.concurrent.atomic.AtomicBoolean(false)

private val autoRunning = java.util.concurrent.atomic.AtomicBoolean(false)

private var lastHostTouchMs = 0L

@Volatile

internal var lastAutoRunMs = 0L

private fun touchHostIfStale(context: Context) {
    val now = System.currentTimeMillis()
    if (now - lastHostTouchMs < HOST_TOUCH_INTERVAL_MS) return
    lastHostTouchMs = now
    ConfigClient.touchHost(context, now)
}

private var watcherContext: Context? = null

private fun lastRunFile(context: Context) = java.io.File(context.filesDir, "spark_last_auto_day")

internal fun lastRunDay(context: Context): String =
    runCatching { lastRunFile(context).readText().trim() }.getOrDefault("")

internal fun markRunDay(
    context: Context,
    day: String,
) {
    runCatching { lastRunFile(context).writeText(day) }
    runCatching { ConfigClient.markRunDay(context, day) }
}

internal fun shouldCheckNow(context: Context): Boolean = true

fun startDayWatcher(application: android.app.Application) {
    if (!watcherInstalled.compareAndSet(false, true)) return
    val context = application.applicationContext ?: application
    watcherContext = context
    application.registerActivityLifecycleCallbacks(
        object : android.app.Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit

            override fun onActivityPaused(activity: android.app.Activity) = Unit

            override fun onActivityStarted(activity: android.app.Activity) {
                val enteredForeground = visibleActivities.getAndIncrement() == 0

                Thread {
                    touchHostIfStale(context)
                    if (enteredForeground) autoRunIfDayChanged(context) else pushSnapshotIfStale(context)
                }.start()
                rescheduleWatcher()
            }

            override fun onActivityStopped(activity: android.app.Activity) {
                if (visibleActivities.decrementAndGet() <= 0) {
                    visibleActivities.set(0)
                    watcherHandler.removeCallbacksAndMessages(null)
                }
            }

            override fun onActivitySaveInstanceState(
                activity: android.app.Activity,
                outState: android.os.Bundle,
            ) = Unit

            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        },
    )
}

private var lastSnapshotFailMs = 0L

private fun rescheduleWatcher() {
    val context = watcherContext ?: return
    watcherHandler.removeCallbacksAndMessages(null)
    if (visibleActivities.get() <= 0) return
    watcherHandler.postDelayed(
        {
            Thread { autoRunIfDayChanged(context) }.start()
            rescheduleWatcher()
        },
        watcherDelayMs(),
    )
}

private fun watcherDelayMs(): Long = 3 * 60_000L

private fun hasPendingFriend(context: Context): Boolean {
    val config = ConfigClient.read(context) ?: return true
    if (!config.enabled) return false
    val today = dayKey(Date())
    val chosen = config.forcedRenew - config.forcedSkip
    return chosen.any { config.sentDays[it] != today }
}

private fun autoRunIfDayChanged(context: Context) {
    if (!hasPendingFriend(context)) return
    if (!autoRunning.compareAndSet(false, true)) return
    try {
        val summary = runRenew(context, respectEnabled = true)
        if (summary.optBoolean("ok")) {
            lastAutoRunMs = System.currentTimeMillis()
            val sent = summary.optJSONArray("sent")?.length() ?: 0
            HostTrace.add(context, "本轮完成：已发 $sent 个")
            markRunDay(context, dayKey(Date()))
        }
        pushSnapshotToModule(context, attempts = 2, syncMedia = true)
    } catch (error: Throwable) {
        ModLog.e("自动发送轮失败", error)
    } finally {
        autoRunning.set(false)
    }
}

internal fun error(message: String): JSONObject = JSONObject().put("ok", false).put("error", message)

data class RefreshOutcome(
    val ok: Boolean,
    val detail: String,
)
