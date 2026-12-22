package com.example.spendwise

import com.example.spendwise.domain.emi.EmiAmortizationCalculator
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.BudgetAlertLevel
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.workbook.AnalysisDateRange
import com.example.spendwise.domain.workbook.AnalysisFilter
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.RecurringBillsDetector
import com.example.spendwise.domain.workbook.RecurringCadence
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3FeaturesTest {
    @Test
    fun analysisFilterRespectsDateRangeBoundaries() {
        val transactions = listOf(
            ImportedTransaction("1", "2026-12-10", "Recent", BigDecimal("100"), ImportedTransactionType.DEBIT),
            ImportedTransaction("2", "2026-11-25", "One Month", BigDecimal("200"), ImportedTransactionType.DEBIT),
            ImportedTransaction("3", "2026-09-20", "Three Months", BigDecimal("300"), ImportedTransactionType.DEBIT),
            ImportedTransaction("4", "2025-11-01", "Over One Year", BigDecimal("400"), ImportedTransactionType.DEBIT),
            ImportedTransaction("5", "2026-12-25", "Future", BigDecimal("500"), ImportedTransactionType.DEBIT),
        )
        val asOf = "2026-12-15"

        assertEquals(
            5,
            AnalysisFilter.filterByDateRange(transactions, AnalysisDateRange.ALL, asOf).size,
        )
        assertEquals(
            listOf("1", "2"),
            AnalysisFilter.filterByDateRange(transactions, AnalysisDateRange.LAST_1M, asOf).map { it.id },
        )
        assertEquals(
            listOf("1", "2", "3"),
            AnalysisFilter.filterByDateRange(transactions, AnalysisDateRange.LAST_3M, asOf).map { it.id },
        )
        assertEquals(
            listOf("1", "2", "3"),
            AnalysisFilter.filterByDateRange(transactions, AnalysisDateRange.LAST_1Y, asOf).map { it.id },
        )
    }

    @Test
    fun budgetPreferencesEvaluateAlertThresholdsAndUpdates() {
        var prefs = BudgetPreferences.DEFAULT
            .withOverallBudget(BigDecimal("1000"))
            .withCategoryBudget("Groceries", BigDecimal("500"))
        assertTrue(prefs.hasAnyBudget)

        val normal = BudgetPreferences.evaluate("Groceries", BigDecimal("350"), BigDecimal("500"))
        assertEquals(BudgetAlertLevel.NORMAL, normal.alertLevel)
        assertEquals(70, normal.percentUsed)

        val warning = BudgetPreferences.evaluate("Groceries", BigDecimal("400"), BigDecimal("500"))
        assertEquals(BudgetAlertLevel.WARNING_80, warning.alertLevel)
        assertEquals(80, warning.percentUsed)

        val exceeded = BudgetPreferences.evaluate("Groceries", BigDecimal("550"), BigDecimal("500"))
        assertEquals(BudgetAlertLevel.EXCEEDED_100, exceeded.alertLevel)
        assertEquals(1f, exceeded.progress, 0.0001f)
        assertEquals(110, exceeded.percentUsed)

        prefs = prefs
            .withOverallBudget(BigDecimal.ZERO)
            .withCategoryBudget("Groceries", null)
        assertNull(prefs.monthlyOverallBudget)
        assertTrue(prefs.categoryBudgets.isEmpty())
        assertTrue(!prefs.hasAnyBudget)
    }

    @Test
    fun recurringBillsDetectorIdentifiesMonthlyAndWeeklyAndRejectsIrregular() {
        val transactions = listOf(
            ImportedTransaction("m1", "2026-09-05", "StreamFlix", BigDecimal("499.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("m2", "2026-10-05", "StreamFlix", BigDecimal("499.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("m3", "2026-11-05", "StreamFlix", BigDecimal("499.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("w1", "2026-11-01", "Milk Basket", BigDecimal("120.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("w2", "2026-11-08", "Milk Basket", BigDecimal("125.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("w3", "2026-11-15", "Milk Basket", BigDecimal("120.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("i1", "2026-10-01", "Random Store", BigDecimal("100.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("i2", "2026-11-01", "Random Store", BigDecimal("450.00"), ImportedTransactionType.DEBIT),
            ImportedTransaction("s1", "2026-11-01", "One Time Shop", BigDecimal("900.00"), ImportedTransactionType.DEBIT),
        )

        val bills = RecurringBillsDetector.detect(transactions)
        assertEquals(2, bills.size)

        val weekly = bills.firstOrNull { it.merchantName.equals("Milk Basket", ignoreCase = true) }
        val monthly = bills.firstOrNull { it.merchantName.equals("StreamFlix", ignoreCase = true) }
        assertEquals(RecurringCadence.WEEKLY, weekly?.cadence)
        assertEquals("2026-11-22", weekly?.nextExpectedDate)
        assertEquals(RecurringCadence.MONTHLY, monthly?.cadence)
        assertEquals("2026-12-05", monthly?.nextExpectedDate)
    }

    @Test
    fun amortizationScheduleAndPrepaymentSimulatorComputeSavings() {
        val zeroInterestPlan = EmiPlan(
            id = "p0",
            name = "Phone",
            lender = "Store",
            monthlyAmount = BigDecimal("1000"),
            totalInstallments = 12,
            paidInstallments = 2,
            nextDueDate = "2027-01-01",
            notes = "",
            totalLoanAmount = BigDecimal("12000"),
            startedDate = "2026-11-01",
        )
        val zeroSchedule = EmiAmortizationCalculator.generateSchedule(zeroInterestPlan)
        assertEquals(12, zeroSchedule.size)
        assertEquals(0, zeroSchedule.last().remainingBalance.compareTo(BigDecimal.ZERO))
        assertEquals(2, zeroSchedule.count { it.isPaid })

        val interestPlan = EmiPlan(
            id = "p1",
            name = "Car Loan",
            lender = "Bank",
            monthlyAmount = BigDecimal("9321.31"),
            totalInstallments = 12,
            paidInstallments = 0,
            nextDueDate = "2026-12-01",
            notes = "",
            totalLoanAmount = BigDecimal("100000"),
            interestRatePerAnnum = BigDecimal("18"),
            startedDate = "2026-12-01",
        )
        val schedule = EmiAmortizationCalculator.generateSchedule(interestPlan)
        assertEquals(12, schedule.size)
        assertEquals(0, schedule.last().remainingBalance.compareTo(BigDecimal.ZERO))
        assertTrue(schedule.all { it.interest >= BigDecimal.ZERO })

        val simulation = EmiAmortizationCalculator.simulatePrepayment(
            plan = interestPlan,
            extraMonthlyAmount = BigDecimal("2000"),
            lumpSumAmount = BigDecimal("10000"),
        )
        assertTrue(simulation.monthsSaved > 0)
        assertTrue(simulation.simulatedMonthsRemaining < simulation.baselineMonthsRemaining)
        assertTrue(simulation.interestSaved > BigDecimal.ZERO)
    }

    @Test
    fun amortizationSchedulePreservesExactImportedDocumentRows() {
        val documentRows = listOf(
            com.example.spendwise.domain.emi.EmiScheduleInstallment(
                number = 1,
                dueDate = "2025-06-15",
                payment = BigDecimal("8859.00"),
                principal = BigDecimal("5411.50"),
                interest = BigDecimal("3447.50"),
                remainingBalance = BigDecimal("244588.50"),
            ),
            com.example.spendwise.domain.emi.EmiScheduleInstallment(
                number = 2,
                dueDate = "2025-07-12",
                payment = BigDecimal("8859.00"),
                principal = BigDecimal("5486.00"),
                interest = BigDecimal("3373.00"),
                remainingBalance = BigDecimal("239102.50"),
            ),
            com.example.spendwise.domain.emi.EmiScheduleInstallment(
                number = 3,
                dueDate = "2025-08-12",
                payment = BigDecimal("8865.25"),
                principal = BigDecimal("239102.50"),
                interest = BigDecimal("0.00"),
                remainingBalance = BigDecimal("0.00"),
            ),
        )
        val plan = EmiPlan(
            id = "doc_plan",
            name = "Document Loan",
            lender = "HDFC",
            monthlyAmount = BigDecimal("8859.00"),
            totalInstallments = 3,
            paidInstallments = 1,
            nextDueDate = "2025-07-12",
            notes = "",
            totalLoanAmount = BigDecimal("250000.00"),
            interestRatePerAnnum = BigDecimal("16.56"),
            startedDate = "2025-06-12",
            scheduleInstallments = documentRows,
            scheduleDocumentName = "hdfc_schedule.pdf",
        )

        val schedule = EmiAmortizationCalculator.generateSchedule(plan)
        assertEquals(3, schedule.size)
        assertEquals("2025-06-15", schedule[0].dueDate)
        assertEquals(BigDecimal("5411.50"), schedule[0].principal)
        assertEquals(BigDecimal("3447.50"), schedule[0].interest)
        assertEquals(BigDecimal("244588.50"), schedule[0].remainingBalance)
        assertTrue(schedule[0].isPaid)

        assertEquals("2025-08-12", schedule[2].dueDate)
        assertEquals(BigDecimal("8865.25"), schedule[2].payment)
        assertEquals(BigDecimal("0.00"), schedule[2].remainingBalance)
        assertEquals(false, schedule[2].isPaid)

        assertEquals(BigDecimal("17724.25").setScale(2), plan.remainingAmount.setScale(2))
        assertEquals("2025-07-12", plan.nextDueDateFor(1))
        assertEquals("2025-08-12", plan.nextDueDateFor(2))

        val simulation = EmiAmortizationCalculator.simulatePrepayment(
            plan = plan,
            extraMonthlyAmount = BigDecimal("50000"),
            lumpSumAmount = BigDecimal("100000"),
        )
        assertEquals(2, simulation.baselineMonthsRemaining)
        assertEquals(BigDecimal("3373.00"), simulation.baselineInterestRemaining)
    }
}
