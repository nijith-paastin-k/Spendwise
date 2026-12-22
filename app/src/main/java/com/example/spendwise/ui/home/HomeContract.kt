package com.example.spendwise.ui.home

import com.example.spendwise.domain.workbook.ImportedSummary

data class HomeUiState(
    val balanceVisible: Boolean = true,
    val summary: ImportedSummary = ImportedSummary.EMPTY,
    val sourceName: String? = null,
    val accountInitial: String? = null,
    val unreadNotificationCount: Int = 0
)

sealed interface HomeIntent {
    data object ToggleBalanceVisibility : HomeIntent
}
