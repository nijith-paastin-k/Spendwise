package com.example.spendwise.domain.export

import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TransactionCategorizer
import com.example.spendwise.domain.workbook.TransactionDescriptionCleaner
import java.math.BigDecimal

data class SpendwiseReportSummary(
    val totalIncome: BigDecimal,
    val totalExpense: BigDecimal,
    val netMovement: BigDecimal,
    val transactionCount: Int,
    val activeEmiCount: Int,
    val totalMonthlyEmi: BigDecimal,
)

object SpendwiseDataExporter {
    fun buildTransactionsCsv(
        transactions: List<ImportedTransaction>,
        currencyPreferences: CurrencyPreferences,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("Date,Description,Category,Type,Amount,Currency,Notes,Tags,Payment Method")
        val sorted = transactions.sortedByDescending { it.date }
        val currencyCode = currencyPreferences.currency.code
        for (transaction in sorted) {
            val cleanedDescription = TransactionDescriptionCleaner.clean(transaction.description)
            val category = TransactionCategorizer.categorize(transaction)
            val converted = currencyPreferences.convert(transaction.amount)
            val amountString = if (converted.compareTo(BigDecimal.ZERO) == 0) {
                "0"
            } else {
                converted.stripTrailingZeros().toPlainString()
            }
            builder.append(csvField(transaction.date))
                .append(',')
                .append(csvField(cleanedDescription))
                .append(',')
                .append(csvField(category))
                .append(',')
                .append(csvField(transaction.type.name))
                .append(',')
                .append(csvField(amountString))
                .append(',')
                .append(csvField(currencyCode))
                .append(',')
                .append(csvField(transaction.notes))
                .append(',')
                .append(csvField(transaction.tags.joinToString("; ")))
                .append(',')
                .append(csvField(transaction.paymentMethod.orEmpty()))
                .append('\n')
        }
        return builder.toString()
    }

    fun buildEmiCsv(
        plans: List<EmiPlan>,
        currencyPreferences: CurrencyPreferences,
    ): String {
        val builder = StringBuilder()
        builder.appendLine("Name,Lender,Monthly Amount,Total Installments,Paid Installments,Remaining Installments,Next Due Date,Status,Currency,Notes")
        val currencyCode = currencyPreferences.currency.code
        for (plan in plans) {
            val convertedMonthly = currencyPreferences.convert(plan.monthlyAmount)
            val status = if (plan.isCompleted) "COMPLETED" else "ACTIVE"
            builder.append(csvField(plan.name))
                .append(',')
                .append(csvField(plan.lender))
                .append(',')
                .append(csvField(convertedMonthly.stripTrailingZeros().toPlainString()))
                .append(',')
                .append(plan.totalInstallments)
                .append(',')
                .append(plan.paidInstallments)
                .append(',')
                .append(plan.remainingInstallments)
                .append(',')
                .append(csvField(plan.nextDueDate))
                .append(',')
                .append(csvField(status))
                .append(',')
                .append(csvField(currencyCode))
                .append(',')
                .append(csvField(plan.notes))
                .append('\n')
        }
        return builder.toString()
    }

    fun buildReportSummary(
        transactions: List<ImportedTransaction>,
        plans: List<EmiPlan>,
    ): SpendwiseReportSummary {
        val income = transactions
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val expense = transactions
            .filter { it.type == ImportedTransactionType.DEBIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val activePlans = plans.filterNot { it.isCompleted }
        val totalMonthlyEmi = activePlans.fold(BigDecimal.ZERO) { acc, plan -> acc + plan.monthlyAmount }
        return SpendwiseReportSummary(
            totalIncome = income,
            totalExpense = expense,
            netMovement = income - expense,
            transactionCount = transactions.size,
            activeEmiCount = activePlans.size,
            totalMonthlyEmi = totalMonthlyEmi,
        )
    }

    internal fun csvField(value: String): String {
        val sanitized = value.replace("\r", " ").replace("\n", " ")
        val needsQuoting = sanitized.contains(',') || sanitized.contains('"')
        return if (needsQuoting) {
            "\"${sanitized.replace("\"", "\"\"")}\""
        } else {
            sanitized
        }
    }
}
