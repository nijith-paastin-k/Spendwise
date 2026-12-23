package com.example.finvault.domain.repository

import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.ImportedTransaction
import java.math.BigDecimal
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class ImportedSession(
    val transactions: List<ImportedTransaction> = emptyList(),
    val sourceName: String? = null
) {
    val hasData: Boolean
        get() = transactions.isNotEmpty()
}

data class MergeImportResult(
    val addedCount: Int,
    val skippedDuplicateCount: Int
)

fun ImportedTransaction.dedupKey(): String {
    val normalizedDate = date.trim()
    val normalizedDescription = description
        .trim()
        .lowercase(Locale.ROOT)
        .replace(WHITESPACE_REGEX, " ")
    val normalizedAmount = if (amount.compareTo(BigDecimal.ZERO) == 0) {
        "0"
    } else {
        amount.stripTrailingZeros().toPlainString()
    }
    return "$normalizedDate|$normalizedDescription|$normalizedAmount|${type.name}"
}

private val WHITESPACE_REGEX = Regex("\\s+")

interface ImportedTransactionStore {
    val session: StateFlow<ImportedSession>
    fun setActiveAccount(accountId: String?)
    suspend fun readTransactionsForAccount(accountId: String?): List<ImportedTransaction>
    fun setImported(transactions: List<ImportedTransaction>, sourceName: String?)
    fun mergeImported(transactions: List<ImportedTransaction>, sourceName: String?): MergeImportResult
    fun addTransaction(transaction: ImportedTransaction)
    fun updateTransaction(transaction: ImportedTransaction)
    fun deleteTransaction(id: String)
    fun deleteTransactions(ids: Set<String>)
    fun recategorizeTransactions(ids: Set<String>, category: String?)
    fun clear()
}

interface ThemePreferenceRepository {
    val themeMode: Flow<AppearanceMode>

    suspend fun setThemeMode(mode: AppearanceMode)
}
