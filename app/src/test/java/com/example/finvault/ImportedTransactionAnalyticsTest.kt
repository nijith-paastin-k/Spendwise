package com.example.finvault

import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.usecase.ExpenseChangeDirection
import com.example.finvault.domain.usecase.ImportedSummary
import com.example.finvault.domain.usecase.ImportedTransactionAnalytics
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportedTransactionAnalyticsTest {
    @Test
    fun emptyTransactionsProduceEmptySummary() {
        val summary = ImportedTransactionAnalytics.summarize(emptyList())

        assertFalse(summary.hasData)
        assertEquals(0, summary.transactionCount)
        assertEquals(ImportedSummary.EMPTY.totalIncomeFormatted, summary.totalIncomeFormatted)
        assertEquals(ImportedSummary.EMPTY.totalExpenseFormatted, summary.totalExpenseFormatted)
        assertNull(summary.latestMonth)
        assertNull(summary.monthComparison)
        assertTrue(summary.emiGroups.isEmpty())
        assertTrue(summary.recentTransactions.isEmpty())
    }

    @Test
    fun showsFullDatesSeparatedByToInDateRangeLabel() {
        val transactions = listOf(
            ImportedTransaction("1", "2026-08-01", "Tea", BigDecimal("20"), ImportedTransactionType.DEBIT),
            ImportedTransaction("2", "2026-12-26", "Groceries", BigDecimal("53"), ImportedTransactionType.DEBIT)
        )

        val summary = ImportedTransactionAnalytics.summarize(transactions)

        assertEquals(
            "01-August-2026 Saturday to 26-December-2026 Saturday",
            summary.dateRangeLabel
        )
    }

    @Test
    fun summarizesTotalsEmiGroupsTopDescriptionsAndMonthComparison() {
        val transactions = listOf(
            ImportedTransaction("1", "2026-10-05", "Salary", BigDecimal("50000.00"), ImportedTransactionType.CREDIT),
            ImportedTransaction("2", "2026-10-10", "Home EMI", BigDecimal("10000.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("3", "2026-10-12", "Rent", BigDecimal("15000.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("4", "2026-11-01", "home emi", BigDecimal("10000.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("5", "2026-11-02", "Groceries", BigDecimal("2500.00"), ImportedTransactionType.DEBIT)
        )

        val summary = ImportedTransactionAnalytics.summarize(transactions)

        assertTrue(summary.hasData)
        assertEquals(5, summary.transactionCount)
        assertEquals(2, summary.emiCount)
        assertEquals(1, summary.emiGroups.size)
        assertEquals(2, summary.emiGroups.first().recordCount)
        assertEquals("Home EMI", summary.emiGroups.first().description)

        val latestMonth = summary.latestMonth!!
        assertEquals("2026-11", latestMonth.key)
        assertEquals(0, latestMonth.incomeCount)
        assertEquals(2, latestMonth.expenseCount)

        val comparison = summary.monthComparison!!
        assertEquals(ExpenseChangeDirection.LOWER, comparison.direction)
        assertEquals("50.0%", comparison.percentText)
        assertEquals("Groceries", summary.latestMonthDebitDescriptions.last().description)
    }

    @Test
    fun cleansLegacyDescriptionsAndAggregatesDailyMonthlyAndCategoryTotals() {
        val transactions = listOf(
            ImportedTransaction("1", "2026-12-15", "Tuesday 54 Jio Recharge Debit", BigDecimal("329.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("2", "2026-12-17", "Thursday 62 1 Tea Debit", BigDecimal("20.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("3", "2026-12-17", "Friday 65 1 Tea Debit", BigDecimal("20.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("4", "2026-12-18", "Saturday 72 1 Tea Debit", BigDecimal("20.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("5", "2026-11-30", "Monday 10 1 Tea Debit", BigDecimal("20.00"), ImportedTransactionType.DEBIT)
        )

        val summary = ImportedTransactionAnalytics.summarize(transactions)

        assertEquals(2, summary.monthCount)
        assertEquals(4, summary.dayCount)
        assertEquals(2, summary.monthlySummaries.size)
        assertEquals(4, summary.dailySummaries.size)

        val bills = summary.overallCategoryBreakdown.first { it.category == "Bills & Recharge" }
        val food = summary.overallCategoryBreakdown.first { it.category == "Food & Drinks" }
        assertEquals(BigDecimal("329.00"), bills.amount)
        assertEquals(BigDecimal("80.00"), food.amount)
        assertEquals(4, food.count)
        assertEquals("Tea", food.items.first().description)
        assertEquals(4, food.items.first().count)

        val dec17 = summary.dailySummaries.first { it.date == "2026-12-17" }
        assertEquals(BigDecimal("40.00"), dec17.expense)
        assertEquals("Food & Drinks", dec17.categoryBreakdown.single().category)
        assertEquals(BigDecimal("40.00"), dec17.categoryBreakdown.single().amount)
        assertEquals(2, dec17.itemBreakdown.single().count)
        assertEquals("Tea", dec17.itemBreakdown.single().description)

        val dec = summary.monthlySummaries.first { it.key == "2026-12" }
        assertEquals(BigDecimal("389.00"), dec.expense)
        assertEquals(2, dec.categoryBreakdown.size)
    }

    @Test
    fun aggregatesMixedQuantityTeaAndSingleEmiForDailyAndMonthlyBreakdowns() {
        val transactions = listOf(
            ImportedTransaction("1", "2026-12-18", "1 Tea", BigDecimal("15.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("2", "2026-12-18", "1 tea", BigDecimal("15.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("3", "2026-12-18", "2 Tea", BigDecimal("30.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("4", "2026-12-18", "HDFC Jumbo Loan EMI", BigDecimal("8859.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("5", "2026-12-19", "Tea", BigDecimal("15.00"), ImportedTransactionType.DEBIT)
        )

        val summary = ImportedTransactionAnalytics.summarize(transactions)

        val dec18 = summary.dailySummaries.first { it.date == "2026-12-18" }
        val emiDay = dec18.itemBreakdown.first { it.description == "HDFC Jumbo Loan EMI" }
        val teaDay = dec18.itemBreakdown.first { it.description == "Tea" }
        assertEquals(1, emiDay.count)
        assertEquals("₹8,859.00", emiDay.amount)
        assertEquals(4, teaDay.count)
        assertEquals("₹60.00", teaDay.amount)

        val decMonth = summary.monthlySummaries.first { it.key == "2026-12" }
        val emiMonth = decMonth.itemBreakdown.first { it.description == "HDFC Jumbo Loan EMI" }
        val teaMonth = decMonth.itemBreakdown.first { it.description == "Tea" }
        assertEquals(1, emiMonth.count)
        assertEquals("₹8,859.00", emiMonth.amount)
        assertEquals(5, teaMonth.count)
        assertEquals("₹75.00", teaMonth.amount)
    }
}
