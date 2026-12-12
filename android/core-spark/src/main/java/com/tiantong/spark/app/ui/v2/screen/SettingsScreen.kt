package com.tiantong.spark.app.ui.v2.screen

import android.app.TimePickerDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.tiantong.spark.app.ui.v2.comp.chips
import com.tiantong.spark.app.ui.v2.comp.gradient
import com.tiantong.spark.app.ui.v2.comp.shape
import com.tiantong.spark.app.alarm.DailyAlarm
import com.tiantong.spark.app.alarm.RootShell
import com.tiantong.spark.app.alarm.WakeLog
import com.tiantong.spark.app.config.RenewRules
import com.tiantong.spark.app.ui.v2.comp.MATCH
import com.tiantong.spark.app.ui.v2.comp.WRAP
import com.tiantong.spark.app.ui.v2.comp.card
import com.tiantong.spark.app.ui.v2.comp.column
import com.tiantong.spark.app.ui.v2.comp.dp
import com.tiantong.spark.app.ui.v2.comp.lp
import com.tiantong.spark.app.ui.v2.comp.note
import com.tiantong.spark.app.ui.v2.comp.row
import com.tiantong.spark.app.ui.v2.comp.settingRow
import com.tiantong.spark.app.ui.v2.comp.toggleRow
import com.tiantong.spark.app.ui.v2.comp.text
import com.tiantong.spark.app.ui.v2.comp.tip
import com.tiantong.spark.app.ui.v2.nav.Page
import com.tiantong.spark.app.ui.v2.nav.PageView
import com.tiantong.spark.app.ui.v2.nav.Shell
import com.tiantong.spark.app.ui.v2.theme.Tokens
import com.tiantong.spark.BuildConfig
import com.tiantong.spark.app.ui.v2.comp.mono
import com.tiantong.spark.app.ui.v2.comp.divider
import com.tiantong.spark.app.ui.v2.comp.dpF

class SettingsScreen(internal val shell: Shell) : PageView {

    internal companion object {
        const val REPO_URL = "https://github.com/tiantong007/io.github.tiantong007.douyinspark"
        const val ISSUE_URL = REPO_URL + "/issues"
        const val DOUYIN_PACKAGE = "com.ss.android.ugc.aweme"
    }

    internal val ctx = shell.context
    private var rootView: LinearLayout? = null

    override fun root(): View {
        val view = rootView ?: ctx.column().also { rootView = it }
        fill(view)
        return view
    }

    override fun refresh() {
        rootView?.let { fill(it) }
    }

    private fun fill(root: LinearLayout) {
        root.removeAllViews()
        val config = shell.state.config
        val autoOn = config.enabled
        val alarmOn = config.alarmHour >= 0

        root.addView(settingsHero())

        addRenewCard(root)

        root.addView(secHead("数据与工具"))
        root.addView(
            ctx.card(8).apply {
                addView(
                    ctx.settingRow(
                        "", "运行日志", "抖音进程最近写下的话", "查看", emoji = "📖",
                        onClick = { showHostLog() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "系统诊断", "安装包自校验", "正常", emoji = "🛡",
                        onClick = { showSelfCheck() },
                    ),
                )
            },
        )

        if (isFullFlavor()) {
            root.addView(
                secHead(
                    "MCP 服务",
                    "full 版工具层内置本地 REST/MCP 服务（默认 127.0.0.1:19320）。关闭后抖音进程重启不再拉起服务，可释放端口。",
                ),
            )
            root.addView(
                ctx.card(8).apply {
                    addView(
                        ctx.toggleRow(
                            "启用 MCP 服务",
                            "关闭并重启抖音后生效；lite 版无此开关",
                            config.mcpEnabled,
                            emoji = "🔌",
                        ) { on ->
                            shell.state.update { it.copy(mcpEnabled = on) }
                            shell.rebuild()
                        },
                    )
                },
            )
        }

        root.addView(secHead("关于"))
        root.addView(
            ctx.card(8).apply {
                addView(ctx.settingRow("", "版本", "", versionText(), emoji = "ℹ️"))
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "许可与来源", "Apache-2.0", "查看", emoji = "📜",
                        onClick = { showLicense() },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "源码", "github.com/tiantong007", "", emoji = "🔗",
                        onClick = {
                            runCatching {
                                ctx.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(REPO_URL),
                                    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                    ),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow("", "使用文档", "", "查看", emoji = "📘", onClick = { shell.go(Page.DOCS) }),
                )
                addView(ctx.divider())
                addView(
                    ctx.settingRow(
                        "", "问题反馈", "GitHub Issues", "打开", emoji = "✉️",
                        onClick = { openUrl(ISSUE_URL) },
                    ),
                )
            },
        )

        root.addView(android.view.View(ctx), ctx.lp(MATCH, 28))
    }

    private fun settingsHero(): View {
        val config = shell.state.config
        val on = config.enabled
        val alarmOn = config.alarmHour >= 0
        val tstr = if (alarmOn) formatClock(config.alarmHour, config.alarmMinute) else "—"
        val frame = android.widget.FrameLayout(ctx).apply {
            background = ctx.gradient(Tokens.HERO_START, Tokens.HERO_END, Tokens.R_XL)
            layoutParams = ctx.lp(MATCH, WRAP, top = 10, bottom = 4)
        }
        val body = ctx.column().apply { setPadding(ctx.dp(18), ctx.dp(14), ctx.dp(18), ctx.dp(15)) }
        frame.addView(body, android.widget.FrameLayout.LayoutParams(MATCH, WRAP))
        body.addView(
            ctx.row().apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    View(ctx).apply { background = ctx.shape(if (on) 0xFF35D0A5.toInt() else 0xFF8A8F98.toInt(), 5) },
                    ctx.lp(5, 5, right = 7),
                )
                addView(ctx.text("每天自动续火花 · " + (if (on) "已开启" else "已关闭"), 11.5f, Tokens.ON_HERO_DIM))
            },
        )
        body.addView(
            ctx.row().apply {
                addView(hstat(tstr, "每天唤醒"), ctx.lp(0, WRAP, 1f))
                addView(hstat("${config.forcedRenew.size}", "选中好友"), ctx.lp(0, WRAP, 1f))
                addView(hstat(if (alarmOn) "正常" else "未启用", "调度兜底"), ctx.lp(0, WRAP, 1f))
            },
            ctx.lp(MATCH, WRAP, top = 10),
        )
        return frame
    }

    private fun hstat(value: String, label: String): View =
        ctx.column().apply {
            addView(ctx.text(value, 18f, Tokens.ON_HERO, bold = true))
            addView(ctx.text(label, 10.5f, Tokens.ON_HERO_FAINT), ctx.lp(WRAP, WRAP, top = 2))
        }

    internal fun groupGap(): View =
        View(ctx).apply { layoutParams = ctx.lp(MATCH, ctx.dp(10)) }

    internal fun secHead(title: String, tip: String = ""): View =
        ctx.row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = ctx.lp(MATCH, WRAP, top = 18, bottom = 8)
            setPadding(ctx.dp(4), 0, ctx.dp(4), 0)
            val accent =
                when {
                    title.startsWith("续火花规则") -> Tokens.INFO
                    title.startsWith("续火花") -> Tokens.ACCENT
                    title.startsWith("数据") -> Tokens.OK
                    else -> Tokens.MUTED
                }
            addView(
                View(ctx).apply { background = ctx.shape(accent, 3) },
                ctx.lp(3, 15, right = 8),
            )
            addView(ctx.text(title, 14.5f, Tokens.INK, bold = true), ctx.lp(0, WRAP, 1f))
            if (tip.isNotBlank()) {
                addView(
                    ctx.text("?", 11f, Tokens.INK_FAINT, bold = true).apply {
                        gravity = Gravity.CENTER
                        background = ctx.shape(Tokens.SEG_BG, 9)
                        isClickable = true
                        setOnClickListener { showTip(title, tip) }
                    },
                    ctx.lp(18, 18),
                )
            }
        }

    @Volatile
    internal var autoStartMap: Map<String, Boolean> = emptyMap()

    @Volatile
    internal var autoStartAt: Map<String, Long> = emptyMap()
    internal val autoStartInflight = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    private fun showSelfCheck() {
        val info = buildString {
            append("版本：").append(versionText()).append('\n')
            append("包名：").append(ctx.packageName).append('\n')
            append("资源指纹：").append(BuildConfig.CONTENT_SHA256.take(16)).append("…\n")
            append("ABI：").append(android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()).append('\n')
            append('\n')
            append("打开界面时会在后台核一遍签名证书与资源指纹，结果写进模块日志：")
            append("「自校验：签名 OK / 资源指纹 OK」。")
        }
        shell.activity.let { activity ->
            com.tiantong.spark.app.ui.v2.comp.Sheet.open(activity, "安装包自校验") { body ->
                body.addView(
                    ctx.mono(info, 12f, Tokens.INK).apply { setLineSpacing(ctx.dpF(4f), 1f) },
                    ctx.lp(MATCH, WRAP, top = 8),
                )
            }
        }
    }

    private fun openUrl(url: String) {
        runCatching {
            ctx.startActivity(
                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { ctx.tip("无法打开浏览器") }
    }

    private fun showLicense() {
        shell.activity.let { activity ->
            com.tiantong.spark.app.ui.v2.comp.Sheet.open(activity, "许可与来源", "Apache-2.0") { body ->
                body.addView(
                    ctx.text(
                        "本模块以 Apache-2.0 发布，包含第三方代码（已修改）。部分抖音 IM 协议与工具命名参考 doumcp 项目（Apache-2.0）。许可全文见仓库根目录的 LICENSE。",
                        13f,
                        Tokens.INK,
                    ).apply { setLineSpacing(ctx.dpF(4f), 1f) },
                    ctx.lp(MATCH, WRAP, top = 8),
                )
            }
        }
    }

    private fun isFullFlavor(): Boolean = ctx.packageName == "io.github.tiantong007.douyinpro"

    private fun versionText(): String =
        runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "${info.versionName}（${info.versionCode}）"
        }.getOrDefault("未知")
}
