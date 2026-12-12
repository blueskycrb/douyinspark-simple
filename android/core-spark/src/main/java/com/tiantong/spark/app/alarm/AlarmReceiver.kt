package com.tiantong.spark.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import com.tiantong.spark.core.ModLog
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.tiantong.spark.app.config.ConfigStore
import com.tiantong.spark.app.config.SparkConfig
import com.tiantong.spark.app.config.ConfigClient
import com.tiantong.spark.app.provider.ConfigContract
import com.tiantong.spark.core.DouToastHelper

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context?,
        intent: Intent?,
    ) {
        val app = context?.applicationContext ?: return
        val config = runCatching { ConfigStore.load(app) }.getOrNull() ?: return
        val action = intent?.action

        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {

            if (config.alarmHour in 0..23) {
                DailyAlarm.schedule(app, config.alarmHour, config.alarmMinute)
            }
            return
        }

        val isRetry = action == DailyAlarm.ACTION_RETRY
        if (action != DailyAlarm.ACTION_ALARM && !isRetry) return
        if (!isRetry && config.alarmHour !in 0..23) return

        if (!isRetry) DailyAlarm.schedule(app, config.alarmHour, config.alarmMinute)

        if (isRetry) {
            runCatching { ConfigStore.update(app) { it.copy(retryPending = true) } }.onFailure { ModLog.w("标记 retryPending 失败：$it") }
        }

        val prevPkg = RootShell.foregroundPackage()
        val wasAwake = RootShell.screenAwake()

        if (config.muteDuringRun) VolumeGuard.mute(app)

        val budgetMs = estimateBudgetMs(config)
        holdProcess(app, budgetMs)
        val baseline = RootShell.modifiedAt(DAY_FILE)
        val startAt = System.currentTimeMillis()
        val method = DailyAlarm.launchDouyin(app)
        WakeLog.record(
            app,
            at = startAt,
            method = method,
            trigger = if (isRetry) "重试闹钟" else "定时闹钟",
            path = DailyAlarm.lastLaunchPath,
            detail = DailyAlarm.lastLaunchError.orEmpty(),
        )
        Log.i(TAG, "闹钟触发(isRetry=$isRetry)：拉起抖音 $method（${DailyAlarm.lastLaunchPath}），基线 mtime=$baseline")
        if (method == DailyAlarm.LaunchMethod.FAILED) {
            WakeLog.finish(app, startAt, "启动失败，未进入等待")
            if (config.muteDuringRun) VolumeGuard.restore(app)
            return
        }
        nudgeHostAutoRun(app)
        watchAndClose(app, baseline, startAt, config, prevPkg, wasAwake, budgetMs)
    }

    private fun nudgeHostAutoRun(app: Context) {
        runCatching {
            app.sendBroadcast(Intent(ConfigContract.ACTION_AUTO_RUN).setPackage(DOUYIN))
        }.onFailure { Log.w(TAG, "发送 AUTO_RUN 失败", it) }
    }

    private fun estimateBudgetMs(config: SparkConfig): Long {
        val candidates = config.snapshots.count { !it.isHidden && config.needsRenewal(it) }
            .coerceAtLeast(1)
        val total = config.snapshots.count { !it.isHidden }.coerceAtLeast(candidates)
        return (total * PER_CONVERSATION_MS + STARTUP_ALLOWANCE_MS)
            .coerceIn(MIN_BUDGET_MS, MAX_BUDGET_MS)
    }

    private fun holdProcess(context: Context, budgetMs: Long) {
        runCatching {
            val manager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            manager
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "douyinspark:alarm")
                .apply {
                    setReferenceCounted(false)
                    acquire(budgetMs)
                }
        }
    }

    private fun watchAndClose(
        app: Context,
        baseline: Long,
        startAt: Long,
        config: SparkConfig,
        prevPkg: String?,
        wasAwake: Boolean,
        budgetMs: Long,
    ) {
        Thread(
            {
                val deadline = System.currentTimeMillis() + budgetMs
                var finished = false
                var escalated = false
                while (System.currentTimeMillis() < deadline) {
                    Thread.sleep(POLL_INTERVAL_MS)
                    nudgeHostAutoRun(app)

                    if (!escalated && System.currentTimeMillis() > deadline - budgetMs + ESCALATE_MS) {
                        escalated = true
                        val cold = DailyAlarm.coldLaunch()
                        Log.i(TAG, "静默拉起未生效，升级为冷启动：$cold（${DailyAlarm.lastLaunchPath}）")
                        ConfigClient.note(app, "闹钟：静默拉起未生效，已升级冷启动（$cold）", System.currentTimeMillis())
                        WakeLog.record(
                            app,
                            method = cold,
                            trigger = "静默超时升级",
                            path = DailyAlarm.lastLaunchPath,
                            detail = "预载 120 秒未记账，改为冷启动",
                        )
                        nudgeHostAutoRun(app)
                    }

                    val ranAt = runCatching { ConfigClient.read(app)?.lastAutoRunAt }.getOrNull() ?: 0L
                    if (ranAt >= startAt || RootShell.modifiedAt(DAY_FILE) > baseline) {
                        Thread.sleep(SETTLE_MS)
                        finished = true
                        val used = (System.currentTimeMillis() - startAt) / 1000
                        WakeLog.finish(app, startAt, "完成：${used} 秒内记账" + if (escalated) "（含升级冷启动）" else "")
                        break
                    }
                }
                if (!finished) {
                    Log.i(TAG, "等了 ${budgetMs / 1000} 秒没等到新一轮记账，仍然收尾")
                    WakeLog.finish(app, startAt, "超时：等了 ${budgetMs / 1000} 秒没记账" + if (escalated) "（已升级冷启动）" else "")
                    runCatching {
                        ConfigClient.note(app, "闹钟：等了 ${budgetMs / 1000} 秒没等到记账（IM 可能未就绪）", System.currentTimeMillis())
                    }
                    DouToastHelper.show(app, "今天没续上：等了 ${budgetMs / 1000} 秒")
                }
                finishRun(app, config, prevPkg, wasAwake)
            },
            "spark-close-watch",
        ).apply { isDaemon = true }.start()
    }

    private fun finishRun(
        app: Context,
        config: SparkConfig,
        prevPkg: String?,
        wasAwake: Boolean,
    ) {
        if (config.muteDuringRun) VolumeGuard.restore(app)
        applyAfterRun(app, config, prevPkg, wasAwake)
    }

    private fun applyAfterRun(
        app: Context,
        config: SparkConfig,
        prevPkg: String?,
        wasAwake: Boolean,
    ) {
        when (config.afterRunAction) {
            "keep" -> Unit
            "kill" -> DailyAlarm.stopDouyin()
            else -> {
                DailyAlarm.stopDouyin()
                if (wasAwake) {
                    val p = prevPkg
                    if (p != null && p != DOUYIN && p != app.packageName) RootShell.launchPackage(p)
                }

            }
        }
    }

    private companion object {
        const val ESCALATE_MS = 120_000L

        const val TAG = "SparkAlarm"
        const val DOUYIN = "com.ss.android.ugc.aweme"
        val DAY_FILE = RootShell.HOST_FILES_DIR + "/spark_last_auto_day"
        const val PER_CONVERSATION_MS = 20_000L
        const val STARTUP_ALLOWANCE_MS = 60_000L
        const val MIN_BUDGET_MS = 180_000L
        const val MAX_BUDGET_MS = 900_000L
        const val POLL_INTERVAL_MS = 10_000L
        const val SETTLE_MS = 3_000L
    }
}
