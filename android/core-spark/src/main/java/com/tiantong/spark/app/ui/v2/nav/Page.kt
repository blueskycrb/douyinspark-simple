package com.tiantong.spark.app.ui.v2.nav

import android.view.View
import com.tiantong.spark.app.ui.v2.theme.Tokens

enum class Page(val label: String, val glyph: String) {
    HOME("状态看板", Tokens.Icon.FIRE),
    TEMPLATES("模板", Tokens.Icon.TEMPLATE),
    SETTINGS("设置", Tokens.Icon.GEAR),
    TOOLS("工具台", Tokens.Icon.SERVER),
    DEBUG("调试", Tokens.Icon.GRAPH),

    RELATION("关系变化", Tokens.Icon.LINK),

    MEDIA("媒体明细", Tokens.Icon.PLAY),

    DOCS("使用文档", Tokens.Icon.BOOK),
    ;

    val drawerLabel: String get() = if (this == HOME) "状态看板" else label

    companion object {

        @Volatile
        var toolsVisible: Boolean = false

        val main: List<Page>
            get() = listOf(HOME, SETTINGS)
    }
}

interface PageView {

    fun root(): View

    fun refresh()

    fun onLeave() {}
}

data class DrawerItem(
    val page: Page,
    val count: Int = 0,
)
