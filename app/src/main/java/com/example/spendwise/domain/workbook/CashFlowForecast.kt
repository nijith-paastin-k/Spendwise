package com.example.spendwise.domain.workbook

import com.example.spendwise.domain.preferences.BudgetAlertEvaluator
import com.example.spendwise.domain.preferences.BudgetCycleWindow
import com.example.spendwise.domain.preferences.BudgetPreferences
import java.math.BigDecimal
import java.math.RoundingMode

data class CashFlowForecastSnapshot(
    val cycleWindow: BudgetCycleWindow,
    val spentInCycle: BigDecimal,
    val incomeInCycle: BigDecimal,
    val remainingBudget: BigDecimal?,
    val safePerDay: BigDecimal?,
    val projectedEndOfCycleSpend: BigDecimal,
    val isOverBudget: Boolean,
    val hasBudget: Boolean,
)

object CashFlowForecast {
    fun calculate(
        transactions: List<ImportedTransaction>,
        budgetPreferences: BudgetPreferences,
        activeMonthlyEmi: BigDecimal = BigDecimal.ZERO,
        asOfDate: String = AnalysisFilter.todayIsoDate(),
    ): CashFlowForecastSnapshot {
        val window = BudgetAlertEvaluator.computeCycleWindow(
            asOfDate = asOfDate,
            cycleStartDay = budgetPreferences.normalizedCycleStartDay,
        )
        val inCycle = transactions.filter { tx ->
            tx.date >= window.startDate && tx.date <= window.endDate
        }
        val spent = inCycle
            .filter { it.type == ImportedTransactionType.DEBIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val income = inCycle
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }

        val dailyBurnRate = if (window.daysElapsed > 0) {
            spent.divide(BigDecimal(window.daysElapsed), 4, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        val projectedSpend = dailyBurnRate
            .multiply(BigDecimal(window.totalDays))
            .setScale(2, RoundingMode.HALF_UP)

        val overallBudget = budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }
        val remainingBudget = overallBudget?.let { limit -> limit - spent - activeMonthlyEmi.coerceAtLeast(BigDecimal.ZERO) }
        val safePerDay = remainingBudget?.let { remaining ->
            remaining.divide(BigDecimal(window.daysRemaining.coerceAtLeast(1)), 2, RoundingMode.HALF_UP)
        }

        return CashFlowForecastSnapshot(
            cycleWindow = window,
            spentInCycle = spent,
            incomeInCycle = income,
            remainingBudget = remainingBudget,
            safePerDay = safePerDay,
            projectedEndOfCycleSpend = projectedSpend,
            isOverBudget = remainingBudget != null && remainingBudget < BigDecimal.ZERO,
            hasBudget = overallBudget != null,
        )
    }
}
