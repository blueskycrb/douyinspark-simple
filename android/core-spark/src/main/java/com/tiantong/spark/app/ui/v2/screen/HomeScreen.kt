package com.tiantong.spark.app.ui.v2.screen

import android.text.TextUtils
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import com.tiantong.spark.app.config.model.ConversationSnapshot
import com.tiantong.spark.app.ui.common.AvatarLoader
import com.tiantong.spark.app.ui.v2.comp.MATCH
import com.tiantong.spark.app.ui.v2.comp.WRAP
import com.tiantong.spark.app.ui.v2.comp.card
import com.tiantong.spark.app.ui.v2.comp.column
import com.tiantong.spark.app.ui.v2.comp.divider
import com.tiantong.spark.app.ui.v2.comp.dp
import com.tiantong.spark.app.ui.v2.comp.emptyState
import com.tiantong.spark.app.ui.v2.comp.field
import com.tiantong.spark.app.ui.v2.comp.lp
import com.tiantong.spark.app.ui.v2.comp.primaryButton
import com.tiantong.spark.app.ui.v2.comp.row
import com.tiantong.spark.app.ui.v2.comp.shape
import com.tiantong.spark.app.ui.v2.comp.switchChip
import com.tiantong.spark.app.ui.v2.comp.text
import com.tiantong.spark.app.ui.v2.comp.textAction
import com.tiantong.spark.app.ui.v2.nav.PageView
import com.tiantong.spark.app.ui.v2.nav.Shell
import com.tiantong.spark.app.ui.v2.state.Membership
import com.tiantong.spark.app.ui.v2.theme.Tokens

class HomeScreen(private val shell: Shell) : PageView {

    private val ctx = shell.context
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
        root.addView(statusCard())
        root.addView(messageCard())
        root.addView(searchRow())
        root.addView(friendList())
    }

    private fun statusCard(): View {
        val state = shell.state
        val chosen = state.visible().filter { state.membershipOf(it.conversationId) == Membership.RENEW }
        val sentToday = chosen.count { state.sentToday(it.conversationId) }
        val pending = chosen.size - sentToday

        return ctx.card().apply {
            background = ctx.shape(Tokens.SURFACE, Tokens.R_XL)
            addView(
                ctx.text(
                    if (state.config.enabled) "每天自动续火花 · 已开启" else "每天自动续火花 · 已关闭",
                    16f, Tokens.INK, bold = true,
                ),
            )
            addView(
                ctx.text("到点自动给选中的好友各发一次，发过当天不再重复。", 12f, Tokens.INK_DIM),
                ctx.lp(MATCH, WRAP, top = 4),
            )
            addView(
                ctx.row().apply {
                    addView(stat("选中好友", chosen.size), ctx.lp(0, WRAP, 1f, top = 14))
                    addView(stat("今日已发", sentToday), ctx.lp(0, WRAP, 1f, top = 14))
                    addView(stat("待发送", pending), ctx.lp(0, WRAP, 1f, top = 14))
                },
            )
        }
    }

    private fun stat(label: String, value: Int): View =
        ctx.column().apply {
            addView(ctx.text("$value", 22f, Tokens.ACCENT, bold = true))
            addView(ctx.text(label, 11.5f, Tokens.INK_DIM), ctx.lp(WRAP, WRAP, top = 2))
        }

    private fun messageCard(): View {
        val state = shell.state
        val box = ctx.card()
        box.addView(ctx.text("每天发送的内容", 14f, Tokens.INK, bold = true))
        box.addView(ctx.text("所有选中好友都发这一句；留空默认「续火花～」。", 11.5f, Tokens.INK_DIM), ctx.lp(MATCH, WRAP, top = 3))

        val input = ctx.field("每天发送的内容", state.config.dailyMessage)
        box.addView(input)
        box.addView(
            ctx.row().apply {
                gravity = android.view.Gravity.END
                addView(
                    ctx.textAction("保存文案") {
                        val text = input.text.toString().trim().ifBlank { "续火花～" }
                        state.update { it.copy(dailyMessage = text) }
                        shell.say("已保存：$text")
                        shell.rebuild()
                    },
                )
            },
            ctx.lp(MATCH, WRAP, top = 2),
        )
        return box
    }

    private fun searchRow(): View {
        val input = ctx.field("搜索好友昵称 / 备注", shell.state.query)
        input.setSingleLine(true)
        input.ellipsize = TextUtils.TruncateAt.END
        input.setOnEditorActionListener { _, _, _ ->
            shell.state.query = input.text.toString()
            shell.rebuild()
            true
        }
        return ctx.row().apply {
            addView(input, ctx.lp(0, WRAP, 1f, top = 10))
            addView(
                ctx.textAction("搜索") {
                    shell.state.query = input.text.toString()
                    shell.rebuild()
                },
                ctx.lp(WRAP, WRAP, left = 6, top = 10),
            )
        }
    }

    private fun friendList(): View {
        val state = shell.state
        val box = ctx.column().apply {
            background = ctx.shape(Tokens.SURFACE, 18)
        }

        val key = state.query.trim()
        val items =
            state.visible().filter {
                key.isEmpty() ||
                    it.displayName.contains(key, ignoreCase = true) ||
                    it.conversationId.contains(key, ignoreCase = true)
            }.sortedBy { it.displayName }

        if (items.isEmpty()) {
            box.addView(
                ctx.emptyState(
                    Tokens.Icon.INFO,
                    if (state.query.isNotBlank()) "没找到这个好友" else "还没有好友列表",
                    "打开一次抖音，回来点刷新即可抓取会话",
                ),
            )
            box.addView(
                ctx.primaryButton("刷新好友列表") { shell.refreshFromHost() },
                ctx.lp(MATCH, WRAP, left = 16, right = 16, bottom = 16),
            )
            return box
        }

        box.addView(
            ctx.text("好友（${items.size}）· 打开开关 = 每天自动发一次", 13.5f, Tokens.INK_DIM, bold = true).apply {
                setPadding(ctx.dp(15), ctx.dp(12), ctx.dp(15), ctx.dp(6))
            },
        )
        items.forEachIndexed { index, snapshot ->
            if (index > 0) box.addView(ctx.divider())
            box.addView(friendRow(snapshot))
        }
        return box
    }

    private fun friendRow(snapshot: ConversationSnapshot): View {
        val state = shell.state
        val id = snapshot.conversationId
        val selected = state.membershipOf(id) == Membership.RENEW
        val sent = state.sentToday(id)

        return ctx.row().apply {
            setPadding(ctx.dp(15), ctx.dp(11), ctx.dp(15), ctx.dp(11))
            minimumHeight = ctx.dp(62)

            addView(
                ImageView(ctx).apply {
                    AvatarLoader.load(ctx, this, snapshot.peerUid.ifBlank { id }, snapshot.displayName, 42)
                },
                ctx.lp(42, 42, right = 12),
            )

            val who = ctx.column().apply {
                addView(
                    ctx.text(snapshot.displayName, 14.5f, Tokens.INK, bold = true).apply {
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    },
                    ctx.lp(MATCH, WRAP),
                )
                addView(
                    ctx.text(
                        if (sent) "今天已发 · 明天再来" else if (selected) "已选中 · 今天还没发" else "未选中",
                        11.5f,
                        if (sent) Tokens.OK else Tokens.INK_DIM,
                    ),
                    ctx.lp(MATCH, WRAP, top = 4),
                )
            }
            addView(who, ctx.lp(0, WRAP, 1f))

            addView(
                ctx.switchChip(selected, onToggle = { on ->
                    state.setMembership(id, if (on) Membership.RENEW else Membership.AUTO)
                    shell.rebuild()
                }),
                ctx.lp(44, 26, left = 8),
            )
        }
    }
}
