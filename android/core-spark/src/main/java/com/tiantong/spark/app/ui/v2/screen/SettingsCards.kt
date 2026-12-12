package com.tiantong.spark.app.ui.v2.screen

import android.view.Gravity
import android.widget.LinearLayout
import com.tiantong.spark.app.alarm.DailyAlarm
import com.tiantong.spark.app.ui.v2.comp.MATCH
import com.tiantong.spark.app.ui.v2.comp.WRAP
import com.tiantong.spark.app.ui.v2.comp.card
import com.tiantong.spark.app.ui.v2.comp.column
import com.tiantong.spark.app.ui.v2.comp.divider
import com.tiantong.spark.app.ui.v2.comp.dp
import com.tiantong.spark.app.ui.v2.comp.emojiChip
import com.tiantong.spark.app.ui.v2.comp.lp
import com.tiantong.spark.app.ui.v2.comp.row
import com.tiantong.spark.app.ui.v2.comp.settingRow
import com.tiantong.spark.app.ui.v2.comp.text
import com.tiantong.spark.app.ui.v2.comp.textAction
import com.tiantong.spark.app.ui.v2.comp.toggleRow
import com.tiantong.spark.app.ui.v2.nav.Page
import com.tiantong.spark.app.ui.v2.theme.Tokens

internal fun SettingsScreen.addRenewCard(root: LinearLayout) {
    val config = shell.state.config
    val autoOn = config.enabled
    val alarmOn = config.alarmHour >= 0

        root.addView(secHead("续火花", "总开关、定时唤醒、检查范围和日志。关掉「自动续火花」只能手动发。"))
        root.addView(
            ctx.card(8).apply {
                addView(
                    ctx.toggleRow("自动续火花", "总开关，关掉后只能手动发", config.enabled, emoji = "🔥") { on ->
                        shell.state.update { it.copy(enabled = on) }
                        shell.rebuild()
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.toggleRow("定时唤醒", "开启后到点自动打开抖音，锁屏也能发", alarmOn, emoji = "⏰", enabled = autoOn) { on ->
                        if (on) {
                            val h = if (config.alarmHour < 0) 8 else config.alarmHour
                            val m = if (config.alarmHour < 0) 0 else config.alarmMinute
                            shell.state.update { it.copy(alarmHour = h, alarmMinute = m, alarmAsked = true) }
                            DailyAlarm.schedule(ctx, h, m)
                        } else {
                            shell.state.update { it.copy(alarmHour = -1) }
                            DailyAlarm.schedule(ctx, -1, 0)
                        }
                        shell.rebuild()
                        if (on) showAlarmPerm()
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "唤醒时间", "每天这个时间自动叫醒抖音",
                        formatClock(config.alarmHour, config.alarmMinute), emoji = "📅",
                        enabled = autoOn && alarmOn, indent = 16, onClick = { pickTime() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "启动方式", launchModeSub(config.launchMode), launchModeLabel(config.launchMode),
                        emoji = "🔀", enabled = autoOn && alarmOn, indent = 16,
                        onClick = { showLaunchModeDialog() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "测试唤醒", "立即跑一次，看现在能不能打开抖音", "测试",
                        emoji = "🧪", enabled = autoOn && alarmOn, indent = 16,
                        onClick = { testWake() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "唤醒权限", alarmPermSummary(), "查看",
                        emoji = "🛡", enabled = autoOn && alarmOn, indent = 16,
                        onClick = { showAlarmPerm() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "调度兜底", "定时唤醒被系统清掉时，每 15 分钟自动补排一次", "正常",
                        emoji = "🛡", enabled = autoOn && alarmOn, indent = 16,
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "唤醒日志", wakeSummary(), "查看", emoji = "📖",
                        enabled = autoOn && alarmOn, indent = 16, onClick = { showWakeLog() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "检查方式", "精简版：每次打开抖音都会检查，发过的当天不再重复", "全天",
                        emoji = "⏱", enabled = false, indent = 16,
                    ),
                )
            },
        )
}

internal fun SettingsScreen.addRulesCard(root: LinearLayout) {
    val config = shell.state.config
    val autoOn = config.enabled
        val rules = config.renewRules
        root.addView(secHead("续火花规则", "只决定哪些会话会被自动续，不改变抖音给出的真实状态；自动续火花关闭时整卡置灰、不生效。"))
        root.addView(
            ctx.card(8).apply {
                addView(
                    ctx.row().apply {
                        if (!autoOn) alpha = 0.38f
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, ctx.dp(11), ctx.dp(4), ctx.dp(11))
                        addView(ctx.emojiChip("⚙"), ctx.lp(30, 30, right = 10))
                        addView(
                            ctx.column().apply {
                                addView(ctx.text("规则状态", Tokens.T_BODY, Tokens.INK))
                                addView(ctx.text("当前按这套规则判定自动续发；调整任一项即为自定义", Tokens.T_SUB, Tokens.INK_DIM), ctx.lp(MATCH, WRAP, top = 3))
                            },
                            ctx.lp(0, WRAP, 1f),
                        )
                        if (rules.isDefault) {
                            addView(ctx.text("默认", Tokens.T_SUB, Tokens.INK_DIM))
                        } else {
                            addView(ctx.textAction("恢复默认", Tokens.ACCENT) { if (autoOn) confirmResetRules() })
                        }
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "火花最少天数", "只续火花天数 ≥ 这个值的会话，0 = 不限；对待重燃再叠加「待重燃门槛」",
                        if (rules.minDays <= 0) "不限" else "≥ ${rules.minDays} 天",
                        emoji = "🔥",
                        enabled = autoOn,
                        onClick = { editInt("火花最少天数（0 = 不限）", rules.minDays, 0, 9999) { v -> updRules { it.copy(minDays = v) } } },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.toggleRow("续「待发」", "今天还没互动、火苗变灰", rules.renewState2, emoji = "💧", enabled = autoOn) { on ->
                        updRules { it.copy(renewState2 = on) }
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.toggleRow("续「待重燃」", "火苗已断、显示 N 天后消失，窗口内连续互发可救回", rules.renewState3, emoji = "🩹", enabled = autoOn) { on ->
                        updRules { it.copy(renewState3 = on) }
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "待重燃门槛", "只救火花天数 ≥ 这个值的待重燃会话，0 = 不限",
                        if (rules.state3MinDays <= 0) "不限" else "≥ ${rules.state3MinDays} 天",
                        emoji = "🔥",
                        enabled = autoOn && rules.renewState3,
                        indent = 16,
                        onClick = { editInt("待重燃门槛（0 = 不限）", rules.state3MinDays, 0, 9999) { v -> updRules { it.copy(state3MinDays = v) } } },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.toggleRow("群聊续火花", "群聊也参与自动续火花；关掉后群聊只能手动或固定发", !rules.skipGroups, emoji = "👥", enabled = autoOn) { on ->
                        updRules { it.copy(skipGroups = !on) }
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "允许发送时段", "只在这个时间段里自动续火花，默认全天",
                        formatWindow(rules.windowStart, rules.windowEnd),
                        emoji = "🕗",
                        enabled = autoOn,
                        onClick = { pickRenewWindow() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "会话间随机间隔", "不同会话之间随机等待；0–0 秒 = 关闭",
                        if (rules.sendGapMinSec <= 0 && rules.sendGapMaxSec <= 0) {
                            "关闭"
                        } else {
                            "${rules.sendGapMinSec}–${rules.sendGapMaxSec} 秒"
                        },
                        emoji = "⏱",
                        enabled = autoOn,
                        onClick = {
                            editInt("发送间隔下限（秒）", rules.sendGapMinSec, 0, 120) { min ->
                                editInt("发送间隔上限（秒）", rules.sendGapMaxSec.coerceAtLeast(min), 0, 120) { max ->
                                    updRules { it.copy(sendGapMinSec = min, sendGapMaxSec = max.coerceAtLeast(min)) }
                                }
                            }
                        },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "连续失败上限", "连续发送失败达到这个数就中止本轮；0 = 不中止",
                        if (rules.maxConsecutiveFailures <= 0) "不中止" else "${rules.maxConsecutiveFailures} 次",
                        emoji = "⚠️",
                        enabled = autoOn,
                        onClick = {
                            editInt("连续失败几次中止本轮（0 = 不中止）", rules.maxConsecutiveFailures, 0, 20) { v ->
                                updRules { it.copy(maxConsecutiveFailures = v) }
                            }
                        },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "单条发送超时", "等待抖音发送回调的最长时间",
                        "${rules.sendTimeoutSec} 秒",
                        emoji = "⏳",
                        enabled = autoOn,
                        onClick = {
                            editInt("单条发送超时（秒）", rules.sendTimeoutSec, 3, 120) { v ->
                                updRules { it.copy(sendTimeoutSec = v) }
                            }
                        },
                    ),
                )
            },
        )
}

internal fun SettingsScreen.addRetryCard(root: LinearLayout) {
    val config = shell.state.config
        root.addView(secHead("补发重试", "对没点亮的会话再发同一条；受上面「允许发送时段」限制。"))
        root.addView(
            ctx.card(8).apply {
                addView(
                    ctx.toggleRow("补发", "对今天还没点亮的会话隔一段再发同一条，直到点亮或用完轮数", config.retryEnabled, emoji = "🔁") { on ->
                        shell.state.update { it.copy(retryEnabled = on, retryPending = false, retryRound = 0) }
                        shell.rebuild()
                    },
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "开始补发时间", "从几点起允许补发；之前不补；也必须在允许发送时段内",
                        if (config.retryStartHour >= 0) formatClock(config.retryStartHour, config.retryStartMinute) else "不限（到点就补）",
                        emoji = "⏰",
                        enabled = config.retryEnabled,
                        indent = 16,
                        onClick = { pickRetryTime() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "每次发几条", "同一个会话一次连发几条相同文案",
                        "${config.retryRepeatCount} 条",
                        emoji = "📤",
                        enabled = config.retryEnabled,
                        indent = 16,
                        onClick = { editInt("每次发几条", config.retryRepeatCount, 1, 20) { v -> shell.state.update { it.copy(retryRepeatCount = v) } } },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "两轮补发间隔", "同一个会话两轮补发之间隔几分钟（系统最小约 15 分钟）",
                        "${config.retryIntervalMin} 分钟",
                        emoji = "⏳",
                        enabled = config.retryEnabled,
                        indent = 16,
                        onClick = { editInt("两轮补发间隔（分钟）", config.retryIntervalMin, 1, 1440) { v -> shell.state.update { it.copy(retryIntervalMin = v) } } },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "最多补发轮数", "每天最多补发几轮，用完就停",
                        "${config.retryMaxRounds} 轮",
                        emoji = "🧮",
                        enabled = config.retryEnabled,
                        indent = 16,
                        onClick = { editInt("最多补发轮数", config.retryMaxRounds, 0, 20) { v -> shell.state.update { it.copy(retryMaxRounds = v) } } },
                    ),
                )
            },
        )
}

internal fun SettingsScreen.addFinishCard(root: LinearLayout) {
    val config = shell.state.config
        root.addView(secHead("任务收尾与运行"))
        root.addView(
            ctx.card(8).apply {
                addView(
                    ctx.settingRow(
                        "", "任务完成后",
                        "收尾动作：回到运行前的应用 / 关闭抖音 / 留在抖音",
                        afterRunLabel(config.afterRunAction), emoji = "↩️", onClick = { showAfterRunDialog() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.toggleRow("运行期间静音", "开跑前把媒体/铃声/通知音量降到 0，跑完恢复原音量", config.muteDuringRun, emoji = "🔇") { on ->
                        shell.state.update { it.copy(muteDuringRun = on) }
                    },
                )
            },
        )
}

internal fun SettingsScreen.addRelationCard(root: LinearLayout) {
    val config = shell.state.config
    root.addView(secHead("关系变化", "每天后台采集一次关注 / 粉丝名单，与本机上一份快照对比，列出新增关注、取关、新粉、掉粉。需完整版（full 包）。"))
    root.addView(
        ctx.card(8).apply {
            addView(
                ctx.toggleRow("每日关系快照", "开启后每次打开抖音顺便采集一次，当天只采一次", config.relationSnapshotEnabled, emoji = "📊") { on ->
                    shell.state.update { it.copy(relationSnapshotEnabled = on) }
                    shell.rebuild()
                },
            )
            addView(ctx.divider())
            addView(
                ctx.settingRow(
                    "", "关系变化", "查看最近一次采集的新增关注 / 取关 / 新粉 / 掉粉", "查看",
                    emoji = "📊", indent = 16, onClick = { shell.go(Page.RELATION) },
                ),
            )
            addView(ctx.divider())
            addView(
                ctx.settingRow(
                    "", "媒体明细", "查看/复制当前作品的视频、音频、封面链接，并管理采集记录", "查看",
                    emoji = "🎬", indent = 16, onClick = { shell.go(Page.MEDIA) },
                ),
            )
        },
    )
}
