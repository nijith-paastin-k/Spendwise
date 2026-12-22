package com.example.spendwise

import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.EmiInterestRateConversion
import com.example.spendwise.domain.emi.EmiScheduleCalculations
import com.example.spendwise.ui.emi.EmiUiState
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmiPlanTest {
    @Test
    fun calculatesRemainingInstallmentsAmountAndProgress() {
        val plan = EmiPlan(
            id = "1",
            name = "BELSTAR Loan",
            lender = "BELSTAR",
            monthlyAmount = BigDecimal("2730.00"),
            totalInstallments = 12,
            paidInstallments = 3,
            nextDueDate = "2027-01-05",
            notes = "",
        )

        assertEquals(9, plan.remainingInstallments)
        assertEquals(BigDecimal("24570.00"), plan.remainingAmount)
        assertEquals(0.25f, plan.progress, 0.001f)
        assertFalse(plan.isCompleted)
    }

    @Test
    fun marksPlanCompletedWhenAllInstallmentsPaid() {
        val plan = EmiPlan(
            id = "2",
            name = "Phone EMI",
            lender = "HDFC",
            monthlyAmount = BigDecimal("4000"),
            totalInstallments = 6,
            paidInstallments = 6,
            nextDueDate = "",
            notes = "",
        )

        assertEquals(0, plan.remainingInstallments)
        assertEquals(BigDecimal.ZERO, plan.remainingAmount)
        assertEquals(1f, plan.progress, 0.001f)
        assertTrue(plan.isCompleted)
    }

    @Test
    fun calculatesPendingEmisFromTenureAndCompletedCount() {
        val state = EmiUiState(totalInstallments = "12", paidInstallments = "3")

        assertEquals(9, state.pendingInstallments)
    }

    @Test
    fun recurringDueDateKeepsAnchorDayAcrossShortMonths() {
        assertEquals(
            "2025-02-28",
            EmiScheduleCalculations.dueDateForCompletedInstallments("2025-01-31", 1),
        )
        assertEquals(
            "2025-03-31",
            EmiScheduleCalculations.dueDateForCompletedInstallments("2025-01-31", 2),
        )
    }

    @Test
    fun validatesRealCalendarDatesAndMigratesLegacyMonthYear() {
        assertTrue(EmiScheduleCalculations.isValidDate("2024-02-29"))
        assertFalse(EmiScheduleCalculations.isValidDate("2025-02-29"))
        assertEquals("2025-01-01", EmiScheduleCalculations.firstDateFromMonthYear("01/2025"))
    }

    @Test
    fun convertsNominalMonthlyAndAnnualInterestRates() {
        assertEquals("18", EmiInterestRateConversion.monthlyToAnnual("1.5"))
        assertEquals("1.5", EmiInterestRateConversion.annualToMonthly("18"))
        val fromAnnual = EmiInterestRateConversion.resolvePair(monthlyRate = "", annualRate = "17.99")
        assertEquals("1.4991666667", fromAnnual.first)
        assertEquals("17.99", fromAnnual.second)
        val fromMonthly = EmiInterestRateConversion.resolvePair(monthlyRate = "1.38", annualRate = "")
        assertEquals("1.38", fromMonthly.first)
        assertEquals("16.56", fromMonthly.second)
        val fromAnnualWithZeroMonthly =
            EmiInterestRateConversion.resolvePair(monthlyRate = "0", annualRate = "17.99")
        assertEquals("1.4991666667", fromAnnualWithZeroMonthly.first)
        assertEquals("17.99", fromAnnualWithZeroMonthly.second)
        val fromMonthlyWithZeroAnnual =
            EmiInterestRateConversion.resolvePair(monthlyRate = "1.38", annualRate = "0")
        assertEquals("1.38", fromMonthlyWithZeroAnnual.first)
        assertEquals("16.56", fromMonthlyWithZeroAnnual.second)
        val noCost = EmiInterestRateConversion.resolvePair(monthlyRate = "0", annualRate = "")
        assertEquals("0", noCost.first)
        assertEquals("0", noCost.second)
        val bothPresent = EmiInterestRateConversion.resolvePair(monthlyRate = "1.38", annualRate = "16.56")
        assertEquals("1.38", bothPresent.first)
        assertEquals("16.56", bothPresent.second)
        assertEquals("2.33", EmiInterestRateConversion.formatDisplayRate(BigDecimal("2.3333333333")))
        assertEquals("1.5", EmiInterestRateConversion.formatDisplayRate(BigDecimal("1.4991666667")))
        assertEquals("28", EmiInterestRateConversion.formatDisplayRate(BigDecimal("28.00")))
        assertEquals("17.99", EmiInterestRateConversion.formatDisplayRate(BigDecimal("17.99")))
        assertEquals("0", EmiInterestRateConversion.formatDisplayRate(BigDecimal.ZERO))
    }

    @Test
    fun estimatesDueInstallmentsFromFirstDueDate() {
        assertEquals(
            19,
            EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = "2025-06-12",
                totalInstallments = 36,
                asOfDate = "2026-12-19",
            ),
        )
        assertEquals(
            0,
            EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = "2027-01-12",
                totalInstallments = 12,
                asOfDate = "2026-12-19",
            ),
        )
        assertEquals(
            12,
            EmiScheduleCalculations.estimateDueInstallments(
                firstDueDate = "2024-01-12",
                totalInstallments = 12,
                asOfDate = "2026-12-19",
            ),
        )
    }

    @Test
    fun matchesEmiDebitsFromStatementWithMonthlyDeduplicationAndPartialCoverage() {
        val plan = EmiPlan(
            id = "hdfc",
            name = "Insta Jumbo Loan",
            lender = "HDFC",
            monthlyAmount = BigDecimal("8859.00"),
            totalInstallments = 36,
            paidInstallments = 0,
            nextDueDate = "2025-06-12",
            startedDate = "2025-06-12",
            notes = "",
        )
        val transactions = listOf(
            com.example.spendwise.domain.workbook.ImportedTransaction(
                id = "1",
                date = "2026-08-12",
                description = "AUTO DEBIT INSTA JUMBO",
                amount = BigDecimal("8859.00"),
                type = com.example.spendwise.domain.workbook.ImportedTransactionType.DEBIT,
            ),
            com.example.spendwise.domain.workbook.ImportedTransaction(
                id = "2",
                date = "2026-08-13",
                description = "HDFC EMI RETRY",
                amount = BigDecimal("8859.00"),
                type = com.example.spendwise.domain.workbook.ImportedTransactionType.DEBIT,
            ),
            com.example.spendwise.domain.workbook.ImportedTransaction(
                id = "3",
                date = "2026-09-14",
                description = "STANDING INSTRUCTION",
                amount = BigDecimal("8859.00"),
                type = com.example.spendwise.domain.workbook.ImportedTransactionType.DEBIT,
            ),
            com.example.spendwise.domain.workbook.ImportedTransaction(
                id = "4",
                date = "2026-10-12",
                description = "EMI REFUND",
                amount = BigDecimal("8859.00"),
                type = com.example.spendwise.domain.workbook.ImportedTransactionType.CREDIT,
            ),
            com.example.spendwise.domain.workbook.ImportedTransaction(
                id = "5",
                date = "2026-11-12",
                description = "GROCERY EMI STORE",
                amount = BigDecimal("1200.00"),
                type = com.example.spendwise.domain.workbook.ImportedTransactionType.DEBIT,
            ),
        )

        val insights = com.example.spendwise.domain.emi.EmiPaymentMatcher.analyze(
            plan = plan,
            transactions = transactions,
            asOfDate = "2026-12-19",
        )

        assertEquals(19, insights.estimatedDueCount)
        assertEquals(17, insights.estimatedPendingCount)
        assertEquals(2, insights.matchedDebitCount)
        assertEquals("2026-09-14", insights.latestMatchedDate)
        assertTrue(insights.hasImportedStatement)
        assertFalse(insights.coversFullSchedule)
    }

    @Test
    fun calculatesCompletedInstallmentsFromCurrentOutstanding() {
        assertEquals(
            18,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("250000.00"),
                currentOutstanding = BigDecimal("140330.00"),
                monthlyAmount = BigDecimal("8859.00"),
                monthlyInterestRatePercent = BigDecimal("1.38"),
                annualInterestRatePercent = BigDecimal.ZERO,
                totalInstallments = 36,
            ),
        )
        assertEquals(
            18,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("250000.00"),
                currentOutstanding = BigDecimal("140330.00"),
                monthlyAmount = BigDecimal("8859.00"),
                monthlyInterestRatePercent = BigDecimal.ZERO,
                annualInterestRatePercent = BigDecimal("16.56"),
                totalInstallments = 36,
            ),
        )
        assertEquals(
            4,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("120000.00"),
                currentOutstanding = BigDecimal("80000.00"),
                monthlyAmount = BigDecimal("10000.00"),
                monthlyInterestRatePercent = BigDecimal.ZERO,
                annualInterestRatePercent = BigDecimal.ZERO,
                totalInstallments = 12,
            ),
        )
        assertEquals(
            36,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("250000.00"),
                currentOutstanding = BigDecimal.ZERO,
                monthlyAmount = BigDecimal("8859.00"),
                monthlyInterestRatePercent = BigDecimal("1.38"),
                annualInterestRatePercent = BigDecimal.ZERO,
                totalInstallments = 36,
            ),
        )
        assertEquals(
            0,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("250000.00"),
                currentOutstanding = BigDecimal("250000.00"),
                monthlyAmount = BigDecimal("8859.00"),
                monthlyInterestRatePercent = BigDecimal("1.38"),
                annualInterestRatePercent = BigDecimal.ZERO,
                totalInstallments = 36,
            ),
        )
        assertEquals(
            null,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("250000.00"),
                currentOutstanding = BigDecimal("140330.00"),
                monthlyAmount = BigDecimal("1000.00"),
                monthlyInterestRatePercent = BigDecimal("1.38"),
                annualInterestRatePercent = BigDecimal.ZERO,
                totalInstallments = 36,
            ),
        )
        assertEquals(
            19,
            EmiScheduleCalculations.estimateCompletedFromOutstanding(
                totalLoanAmount = BigDecimal("100000.00"),
                currentOutstanding = BigDecimal("53892.00"),
                monthlyAmount = BigDecimal("3615.00"),
                monthlyInterestRatePercent = BigDecimal("17.99"),
                annualInterestRatePercent = BigDecimal("17.99"),
                totalInstallments = 36,
            ),
        )
    }
}
