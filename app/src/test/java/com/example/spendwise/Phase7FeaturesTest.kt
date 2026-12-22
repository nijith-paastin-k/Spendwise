package com.example.spendwise

import com.example.spendwise.domain.preferences.BudgetAlertEvaluator
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.workbook.AnalysisDateRange
import com.example.spendwise.domain.workbook.AnalysisFilter
import com.example.spendwise.domain.workbook.CashFlowForecast
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7FeaturesTest {

    @Test
    fun computeCycleWindow_customStartDayBeforeAndAfterBoundary() {
        val beforeBoundary = BudgetAlertEvaluator.computeCycleWindow(
            asOfDate = "2026-03-10",
            cycleStartDay = 15,
        )
        assertEquals("2026-02-15", beforeBoundary.startDate)
        assertEquals("2026-03-14", beforeBoundary.endDate)
        assertEquals(28, beforeBoundary.totalDays)
        assertEquals(24, beforeBoundary.daysElapsed)
        assertEquals(5, beforeBoundary.daysRemaining)

        val onBoundary = BudgetAlertEvaluator.computeCycleWindow(
            asOfDate = "2026-03-15",
            cycleStartDay = 15,
        )
        assertEquals("2026-03-15", onBoundary.startDate)
        assertEquals("2026-04-14", onBoundary.endDate)
        assertEquals(1, onBoundary.daysElapsed)
    }

    @Test
    fun computeCycleWindow_day28MonthRollover() {
        val window = BudgetAlertEvaluator.computeCycleWindow(
            asOfDate = "2026-01-10",
            cycleStartDay = 28,
        )
        assertEquals("2025-12-28", window.startDate)
        assertEquals("2026-01-27", window.endDate)
        assertEquals(31, window.totalDays)
    }

    @Test
    fun generateThresholdAlerts_emitsDeduplicated80And100Alerts() {
        val prefs = BudgetPreferences(
            monthlyOverallBudget = BigDecimal("1000"),
            categoryBudgets = mapOf("Food" to BigDecimal("200")),
            cycleStartDay = 1,
        )
        val txs = listOf(
            ImportedTransaction(
                id = "1",
                date = "2026-05-05",
                description = "Swiggy order",
                amount = BigDecimal("210"),
                type = ImportedTransactionType.DEBIT,
                categoryOverride = "Food",
            ),
            ImportedTransaction(
                id = "2",
                date = "2026-05-06",
                description = "Electronics store",
                amount = BigDecimal("600"),
                type = ImportedTransactionType.DEBIT,
                categoryOverride = "Shopping",
            ),
        )
        val alerts = BudgetAlertEvaluator.generateThresholdAlerts(
            transactions = txs,
            budgetPreferences = prefs,
            asOfDate = "2026-05-10",
            currencyPreferences = CurrencyPreferences.DEFAULT,
            nowMillis = 1_000L,
        )
        assertEquals(2, alerts.size)
        val ids = alerts.map { it.id }.toSet()
        assertTrue(ids.contains("budget_alert_2026-05-01_2026-05-31_overall_monthly_budget_80"))
        assertTrue(ids.contains("budget_alert_2026-05-01_2026-05-31_food_100"))
    }

    @Test
    fun cashFlowForecast_computesSafePerDayAndOverBudget() {
        val txs = listOf(
            ImportedTransaction(
                id = "1",
                date = "2026-06-05",
                description = "Rent",
                amount = BigDecimal("500"),
                type = ImportedTransactionType.DEBIT,
            ),
            ImportedTransaction(
                id = "2",
                date = "2026-06-06",
                description = "Salary",
                amount = BigDecimal("3000"),
                type = ImportedTransactionType.CREDIT,
            ),
        )
        val snapshot = CashFlowForecast.calculate(
            transactions = txs,
            budgetPreferences = BudgetPreferences(monthlyOverallBudget = BigDecimal("1500")),
            activeMonthlyEmi = BigDecimal("200"),
            asOfDate = "2026-06-10",
        )
        assertTrue(snapshot.hasBudget)
        assertFalse(snapshot.isOverBudget)
        assertEquals(BigDecimal("800"), snapshot.remainingBudget)
        assertNotNull(snapshot.safePerDay)
        assertEquals(BigDecimal("1500.00"), snapshot.projectedEndOfCycleSpend)
        assertEquals(BigDecimal("3000"), snapshot.incomeInCycle)

        val overSnapshot = CashFlowForecast.calculate(
            transactions = txs,
            budgetPreferences = BudgetPreferences(monthlyOverallBudget = BigDecimal("600")),
            activeMonthlyEmi = BigDecimal("200"),
            asOfDate = "2026-06-10",
        )
        assertTrue(overSnapshot.isOverBudget)
        assertEquals(BigDecimal("-100"), overSnapshot.remainingBudget)
    }

    @Test
    fun savingsGoal_progressAndSuggestedMonthlyContribution() {
        val goal = SavingsGoal(
            id = "g1",
            name = "Emergency Fund",
            targetAmount = BigDecimal("12000"),
            savedAmount = BigDecimal("3000"),
            targetDate = "2026-09-01",
        )
        assertEquals(BigDecimal("9000"), goal.remainingAmount)
        assertEquals(0.25f, goal.progressFraction, 0.0001f)
        assertFalse(goal.isCompleted)
        val suggested = goal.suggestedMonthlyContribution(asOfDate = "2026-06-01")
        assertNotNull(suggested)
        assertTrue(suggested!! > BigDecimal("2900"))

        val done = goal.copy(savedAmount = BigDecimal("12000"))
        assertTrue(done.isCompleted)
        assertEquals(1f, done.progressFraction, 0.0001f)
        assertNull(done.suggestedMonthlyContribution(asOfDate = "2026-06-01"))
    }

    @Test
    fun analysisFilter_customDateRangeFiltersInclusively() {
        val txs = listOf(
            ImportedTransaction("1", "2026-01-10", "A", BigDecimal("10"), ImportedTransactionType.DEBIT),
            ImportedTransaction("2", "2026-02-15", "B", BigDecimal("20"), ImportedTransactionType.DEBIT),
            ImportedTransaction("3", "2026-03-01", "C", BigDecimal("30"), ImportedTransactionType.DEBIT),
            ImportedTransaction("4", "2026-04-01", "D", BigDecimal("40"), ImportedTransactionType.DEBIT),
        )
        val filtered = AnalysisFilter.filterByDateRange(
            transactions = txs,
            range = AnalysisDateRange.CUSTOM,
            customStartDate = "2026-02-01",
            customEndDate = "2026-03-01",
        )
        assertEquals(listOf("2", "3"), filtered.map { it.id })
    }
}
