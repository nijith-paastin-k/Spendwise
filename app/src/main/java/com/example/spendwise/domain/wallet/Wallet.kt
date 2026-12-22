package com.example.spendwise.domain.wallet

import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.coroutines.flow.Flow

enum class WalletType(val label: String) {
    BANK("Bank"),
    CASH("Cash"),
    UPI("UPI"),
    CREDIT_CARD("Credit Card");

    companion object {
        fun fromStored(value: String?): WalletType =
            entries.firstOrNull { it.name == value } ?: BANK
    }
}

data class Wallet(
    val id: String,
    val name: String,
    val type: WalletType,
    val openingBalance: BigDecimal = BigDecimal.ZERO,
    val creditLimit: BigDecimal? = null,
    val billingDay: Int? = null,
)

data class WalletSummary(
    val wallet: Wallet,
    val currentBalance: BigDecimal,
    val totalCredits: BigDecimal,
    val totalDebits: BigDecimal,
    val transactionCount: Int,
    val creditUtilizationPercent: Int?,
)

object WalletCalculations {
    fun summarize(
        wallets: List<Wallet>,
        transactions: List<ImportedTransaction>,
    ): List<WalletSummary> {
        if (wallets.isEmpty()) return emptyList()
        val grouped = transactions.groupBy { it.walletId }
        return wallets.map { wallet ->
            val walletTxs = grouped[wallet.id].orEmpty()
            val credits = walletTxs
                .filter { it.type == ImportedTransactionType.CREDIT }
                .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            val debits = walletTxs
                .filter { it.type == ImportedTransactionType.DEBIT }
                .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
            val balance = if (wallet.type == WalletType.CREDIT_CARD) {
                (wallet.openingBalance + debits - credits).coerceAtLeast(BigDecimal.ZERO)
            } else {
                wallet.openingBalance + credits - debits
            }
            val limit = wallet.creditLimit?.takeIf { it > BigDecimal.ZERO }
            val utilization = if (wallet.type == WalletType.CREDIT_CARD && limit != null) {
                balance
                    .multiply(BigDecimal(100))
                    .divide(limit, 0, RoundingMode.HALF_UP)
                    .toInt()
                    .coerceIn(0, 999)
            } else {
                null
            }
            WalletSummary(
                wallet = wallet,
                currentBalance = balance,
                totalCredits = credits,
                totalDebits = debits,
                transactionCount = walletTxs.size,
                creditUtilizationPercent = utilization,
            )
        }
    }

    fun totalNetBalance(summaries: List<WalletSummary>): BigDecimal =
        summaries.fold(BigDecimal.ZERO) { acc, summary ->
            if (summary.wallet.type == WalletType.CREDIT_CARD) {
                acc - summary.currentBalance
            } else {
                acc + summary.currentBalance
            }
        }

    fun unassignedCount(
        wallets: List<Wallet>,
        transactions: List<ImportedTransaction>,
    ): Int {
        val validIds = wallets.mapTo(HashSet()) { it.id }
        return transactions.count { tx -> tx.walletId == null || tx.walletId !in validIds }
    }
}

interface WalletRepository {
    val wallets: Flow<List<Wallet>>
    suspend fun saveWallet(wallet: Wallet)
    suspend fun deleteWallet(walletId: String)
}
