package com.example.spendwise.domain.emi

import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.abs

data class EmiPaymentInsights(
    val calculatedFromOutstanding: Int? = null,
    val calculatedPendingFromOutstanding: Int = 0,
    val estimatedDueCount: Int = 0,
    val estimatedPendingCount: Int = 0,
    val matchedDebitCount: Int = 0,
    val latestMatchedDate: String = "",
    val statementStartDate: String = "",
    val statementEndDate: String = "",
    val hasImportedStatement: Boolean = false,
    val coversFullSchedule: Boolean = false,
)

object EmiPaymentMatcher {
    fun analyze(
        plan: EmiPlan,
        transactions: List<ImportedTransaction>,
        asOfDate: String = EmiScheduleCalculations.todayIsoDate(),
    ): EmiPaymentInsights {
        val calculatedCompleted = EmiScheduleCalculations.estimateCompletedFromOutstanding(
            totalLoanAmount = plan.totalLoanAmount,
            currentOutstanding = plan.currentOutstanding,
            monthlyAmount = plan.monthlyAmount,
            monthlyInterestRatePercent = plan.interestRatePerMonth,
            annualInterestRatePercent = plan.interestRatePerAnnum,
            totalInstallments = plan.totalInstallments,
        )
        val calculatedPending = if (calculatedCompleted != null) {
            (plan.totalInstallments - calculatedCompleted).coerceAtLeast(0)
        } else {
            0
        }

        val effectiveStartDate = plan.startedDate.takeIf(EmiScheduleCalculations::isValidDate)
            ?: plan.nextDueDate.takeIf(EmiScheduleCalculations::isValidDate)
            .orEmpty()
        val estimatedDue = if (effectiveStartDate.isNotEmpty() && plan.totalInstallments > 0) {
            EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = effectiveStartDate,
                totalInstallments = plan.totalInstallments,
                asOfDate = asOfDate,
            )
        } else {
            0
        }
        val estimatedPending = (plan.totalInstallments - estimatedDue).coerceAtLeast(0)

        if (transactions.isEmpty()) {
            return EmiPaymentInsights(
                calculatedFromOutstanding = calculatedCompleted,
                calculatedPendingFromOutstanding = calculatedPending,
                estimatedDueCount = estimatedDue,
                estimatedPendingCount = estimatedPending,
                hasImportedStatement = false,
            )
        }

        val validDatedTransactions = transactions.filter { EmiScheduleCalculations.isValidDate(it.date) }
        val statementStart = validDatedTransactions.minOfOrNull(ImportedTransaction::date).orEmpty()
        val statementEnd = validDatedTransactions.maxOfOrNull(ImportedTransaction::date).orEmpty()
        val anchorDay = effectiveStartDate.substringAfterLast('-').toIntOrNull()
        val keywords = buildKeywords(plan)

        val matchedByMonth = LinkedHashMap<String, String>()
        validDatedTransactions
            .asSequence()
            .filter { it.type == ImportedTransactionType.DEBIT }
            .filter { effectiveStartDate.isEmpty() || it.date >= effectiveStartDate }
            .filter { (it.amount.subtract(plan.monthlyAmount)).abs() <= AMOUNT_TOLERANCE }
            .filter { tx ->
                matchesDescription(tx.description, keywords) ||
                    isNearAnchorDay(tx.date, anchorDay)
            }
            .sortedBy(ImportedTransaction::date)
            .forEach { tx ->
                val billingMonth = tx.date.take(7)
                matchedByMonth.putIfAbsent(billingMonth, tx.date)
            }

        val matchedDates = matchedByMonth.values.toList()
        val coversFull = effectiveStartDate.isNotEmpty() &&
            statementStart.isNotEmpty() &&
            statementStart <= effectiveStartDate

        return EmiPaymentInsights(
            calculatedFromOutstanding = calculatedCompleted,
            calculatedPendingFromOutstanding = calculatedPending,
            estimatedDueCount = estimatedDue,
            estimatedPendingCount = estimatedPending,
            matchedDebitCount = matchedDates.size.coerceAtMost(plan.totalInstallments.coerceAtLeast(matchedDates.size)),
            latestMatchedDate = matchedDates.lastOrNull().orEmpty(),
            statementStartDate = statementStart,
            statementEndDate = statementEnd,
            hasImportedStatement = true,
            coversFullSchedule = coversFull,
        )
    }

    private fun buildKeywords(plan: EmiPlan): Set<String> {
        val rawTokens = "${plan.name} ${plan.lender} ${plan.emiType}"
            .lowercase(Locale.ROOT)
            .split(TOKEN_SPLIT_REGEX)
            .filter { it.length >= MIN_KEYWORD_LENGTH && it !in GENERIC_STOP_WORDS }
        return GENERIC_EMI_KEYWORDS + rawTokens
    }

    private fun matchesDescription(description: String, keywords: Set<String>): Boolean {
        val normalized = description.lowercase(Locale.ROOT)
        return keywords.any { keyword -> normalized.contains(keyword) }
    }

    private fun isNearAnchorDay(isoDate: String, anchorDay: Int?): Boolean {
        if (anchorDay == null) return false
        val day = isoDate.substringAfterLast('-').toIntOrNull() ?: return false
        val directDiff = abs(day - anchorDay)
        val wrappedDiff = 30 - directDiff
        return minOf(directDiff, wrappedDiff) <= DUE_DAY_WINDOW
    }

    private val AMOUNT_TOLERANCE = BigDecimal("1.00")
    private val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9]+""")
    private val GENERIC_EMI_KEYWORDS = setOf("emi", "loan", "instalment", "installment", "jumbo")
    private val GENERIC_STOP_WORDS = setOf(
        "the", "and", "for", "with", "from", "bank", "card", "personal", "home",
        "auto", "plan", "monthly", "debit", "payment",
    )
    private const val MIN_KEYWORD_LENGTH = 4
    private const val DUE_DAY_WINDOW = 5
}
