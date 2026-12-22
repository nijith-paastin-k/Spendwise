package com.example.spendwise.ui.navigation

object AdaptiveLayout {
    const val EXPANDED_WIDTH_BREAKPOINT_DP = 600
    const val TWO_PANE_WIDTH_BREAKPOINT_DP = 840
    const val MAX_CONTENT_WIDTH_DP = 960

    fun isExpandedWidth(widthDp: Int): Boolean = widthDp >= EXPANDED_WIDTH_BREAKPOINT_DP

    fun isTwoPaneWidth(widthDp: Int): Boolean = widthDp >= TWO_PANE_WIDTH_BREAKPOINT_DP
}
