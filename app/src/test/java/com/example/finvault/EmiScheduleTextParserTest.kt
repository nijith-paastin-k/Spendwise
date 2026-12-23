package com.example.finvault

import com.example.finvault.presentation.utils.EmiScheduleTextParser
import org.junit.Assert.assertEquals
import org.junit.Test

class EmiScheduleTextParserTest {
    @Test
    fun extractsCommonRepaymentScheduleFields() {
        val details = EmiScheduleTextParser.parse(
            """
                Borrower Name: Ravi Kumar
                Loan Type: Personal Loan
                Total Loan Amount: INR 500,000.00
                Current Outstanding: INR 320,000.00
                Tenure: 36 months
                Interest Rate per month: 1.25%
                Interest Rate: 15% p.a.
                Monthly EMI: INR 15,000.00
                EMI Start Date: 05/01/2025
                EMIs pending: 24
            """.trimIndent(),
        )

        assertEquals("Ravi Kumar", details.name)
        assertEquals("Personal Loan", details.emiType)
        assertEquals("500000.00", details.totalLoanAmount)
        assertEquals("320000.00", details.currentOutstanding)
        assertEquals("36", details.totalInstallments)
        assertEquals("12", details.paidInstallments)
        assertEquals("1.25", details.interestRatePerMonth)
        assertEquals("15", details.interestRatePerAnnum)
        assertEquals("15000.00", details.monthlyAmount)
        assertEquals("2025-01-05", details.startedDate)
    }

    @Test
    fun doesNotTreatLoanDisbursementAsFirstDueDateAndRejectsInvalidDate() {
        val details = EmiScheduleTextParser.parse(
            """
                Total loan amount: 100000
                Monthly EMI: 5000
                Disbursement date: 05/01/2025
                EMI Start Date: 31/02/2025
            """.trimIndent(),
        )

        assertEquals("", details.startedDate)
    }

    @Test
    fun extractsHdfcKeyFactStatementAndLeavesUnverifiedValuesBlank() {
        val details = EmiScheduleTextParser.parse(
            """
                Date -14-May-2025
                We are pleased to grant the loan amount as per your request.
                Subject: Insta Jumbo Loan Account: [redacted]
                Insta Jumbo card no. [redacted]
                Loan no. [redacted]
                Unsecured Loan Type Insta Jumbo Loan
                Amount Rs.250000.00
                Fixed Interest Rate 1.38% p.m.
                Tenure 36 Months
                EMI Rs.8859.00
                Applicant Name-[redacted]
                2 Sanctioned Loan amount
                (In Rupees)
                250000.00
                5 Instalment Details
                Type of Instalments Number of EPIs EPI(Rs) Commencement of
                repayment, post sanction
                Monthly 36 Months 8859.00 12-06-2025
                6 Interest rate p.a.(%) and type(Fixed or floating or hybrid)
                16.56, Fixed
                Instalment No.
                EMI billing date
                Outstanding Principal (in Rupees)
                Principal (in Rupees)
                Interest (in Rupees)
                Instalment (in Rupees)
                18 12-11-2026 140330.00 6828.00 2031.00 8859.00
            """.trimIndent(),
        )

        assertEquals("Insta Jumbo Loan", details.name)
        assertEquals("Insta Jumbo Loan", details.emiType)
        assertEquals("250000.00", details.totalLoanAmount)
        assertEquals("", details.currentOutstanding)
        assertEquals("8859.00", details.monthlyAmount)
        assertEquals("1.38", details.interestRatePerMonth)
        assertEquals("16.56", details.interestRatePerAnnum)
        assertEquals("36", details.totalInstallments)
        assertEquals("", details.paidInstallments)
        assertEquals("2025-06-12", details.startedDate)
    }

    @Test
    fun extractsFieldsWithNonBreakingSpacesAndQualifierLines() {
        val nbsp = '\u00A0'
        val details = EmiScheduleTextParser.parse(
            """
                Total${nbsp}Loan${nbsp}Amount (in${nbsp}Rs.)
                2,50,000.00
                Tenure (in months)
                36
                EMI Amt
                Rs.${nbsp}8,859.00
            """.trimIndent(),
        )

        assertEquals("250000.00", details.totalLoanAmount)
        assertEquals("36", details.totalInstallments)
        assertEquals("8859.00", details.monthlyAmount)
    }

    @Test
    fun convertsYearQualifierTenureToMonths() {
        val details = EmiScheduleTextParser.parse(
            """
                Sanctioned Loan Amount: 500000
                Tenure (in years)
                3
                Monthly EMI: 15000
            """.trimIndent(),
        )

        assertEquals("36", details.totalInstallments)
    }

    @Test
    fun suggestsPaidCountFromScheduleTableOutstandingMatch() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 250000.00
                Current Outstanding: 140330.00
                Monthly EMI: 8859.00
                Tenure: 36 months
                17 12-10-2026 147158.00 6735.00 2124.00 8859.00
                18 12-11-2026 140330.00 6828.00 2031.00 8859.00
                19 12-12-2026 133408.00 6922.00 1937.00 8859.00
            """.trimIndent(),
            todayDate = "2026-12-19",
        )

        assertEquals("", details.paidInstallments)
        assertEquals(3, details.scheduleRowsDetected)
        assertEquals("18", details.suggestedPaidInstallments)
        assertEquals(
            com.example.finvault.domain.model.EmiPaidSuggestionSource.SCHEDULE_OUTSTANDING_MATCH,
            details.suggestedPaidSource,
        )
    }

    @Test
    fun suggestsPaidCountFromScheduleBillingDatesWhenOutstandingMissing() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 250000.00
                Monthly EMI: 8859.00
                Tenure: 36 months
                1 12-06-2025 244591.00 5409.00 3450.00 8859.00
                2 12-07-2025 239107.00 5484.00 3375.00 8859.00
                3 12-08-2025 233548.00 5559.00 3300.00 8859.00
            """.trimIndent(),
            todayDate = "2025-07-20",
        )

        assertEquals("2", details.suggestedPaidInstallments)
        assertEquals(
            com.example.finvault.domain.model.EmiPaidSuggestionSource.SCHEDULE_DATE_MATCH,
            details.suggestedPaidSource,
        )
    }

    @Test
    fun fallsBackToDueDateEstimateWhenNoScheduleRowsPresent() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 250000.00
                Monthly EMI: 8859.00
                Tenure: 36 months
                First EMI Date: 12-06-2025
            """.trimIndent(),
            todayDate = "2026-12-19",
        )

        assertEquals("19", details.suggestedPaidInstallments)
        assertEquals(
            com.example.finvault.domain.model.EmiPaidSuggestionSource.DUE_DATE_ESTIMATE,
            details.suggestedPaidSource,
        )
    }

    @Test
    fun calculatesPaidCountFromOutstandingFormulaWhenScheduleRowsAbsent() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 250000.00
                Current Outstanding: 140330.00
                Monthly EMI: 8859.00
                Interest Rate per month: 1.38%
                Tenure: 36 months
                First EMI Date: 12-06-2025
            """.trimIndent(),
            todayDate = "2026-12-19",
        )

        assertEquals("18", details.suggestedPaidInstallments)
        assertEquals(
            com.example.finvault.domain.model.EmiPaidSuggestionSource.OUTSTANDING_FORMULA,
            details.suggestedPaidSource,
        )
    }

    @Test
    fun ignoresMidSentenceSubjectClauseAndDoesNotMisclassifyAnnualRateAsMonthly() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Loan Type: Personal Loan
                Interest rate (subject to change as per Reserve Bank of India (RBI) directives / Bank policies from time to time) which is
                Interest Rate: 17.99% p.a. (monthly rests)
                Total Loan Amount: 100000.00
                Current Outstanding: 53892.00
                Monthly EMI: 3615.00
                Tenure: 36 months
            """.trimIndent(),
            todayDate = "2026-12-19",
        )

        assertEquals("Personal Loan", details.name)
        assertEquals("", details.interestRatePerMonth)
        assertEquals("17.99", details.interestRatePerAnnum)
        assertEquals("19", details.suggestedPaidInstallments)
    }

    @Test
    fun ignoresDisclaimerClauseWhenSubjectLabelAppearsBeforeIt() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Loan Type: Personal Loan
                Subject: to changes in any of the variables mentioned above
                Interest Rate: 17.99% p.a.
                Total Loan Amount: 175000.00
                Current Outstanding: 96745.00
                Tenure: 36 months
            """.trimIndent(),
            todayDate = "2026-12-19",
        )

        assertEquals("Personal Loan", details.name)
        assertEquals("", details.interestRatePerMonth)
        assertEquals("17.99", details.interestRatePerAnnum)
    }

    @Test
    fun parsesExactColumnsFromHdfcStyleScheduleTable() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 250000.00
                Monthly EMI: 8859.00
                Tenure: 36 months
                Instalment No.
                EMI billing date
                Outstanding Principal (in Rupees)
                Principal (in Rupees)
                Interest (in Rupees)
                Instalment (in Rupees)
                1 12-06-2025 244591.00 5409.00 3450.00 8859.00
                2 12-07-2025 239107.00 5484.00 3375.00 8859.00
                3 12-08-2025 233548.00 5559.00 3300.00 8859.00
            """.trimIndent(),
            todayDate = "2025-07-20",
        )

        assertEquals(3, details.scheduleInstallments.size)
        val first = details.scheduleInstallments[0]
        assertEquals(1, first.number)
        assertEquals("2025-06-12", first.dueDate)
        assertEquals("244591.00", first.remainingBalance?.toPlainString())
        assertEquals("5409.00", first.principal?.toPlainString())
        assertEquals("3450.00", first.interest?.toPlainString())
        assertEquals("8859.00", first.payment?.toPlainString())

        val third = details.scheduleInstallments[2]
        assertEquals(3, third.number)
        assertEquals("2025-08-12", third.dueDate)
        assertEquals("233548.00", third.remainingBalance?.toPlainString())
        assertEquals("5559.00", third.principal?.toPlainString())
        assertEquals("3300.00", third.interest?.toPlainString())
        assertEquals("8859.00", third.payment?.toPlainString())
    }

    @Test
    fun parsesExactColumnsFromStandardClosingBalanceLastLayoutWithStatus() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 100000.00
                Monthly EMI: 9321.31
                Tenure: 12 months
                No.  Date        EMI       Principal  Interest  Closing Balance  Status
                1    01/01/2026  9321.31   7821.31    1500.00   92178.69         Paid
                2    01/02/2026  9321.31   7938.63    1382.68   84240.06         Paid
                3    01/03/2026  9321.31   8057.71    1263.60   76182.35         Pending
            """.trimIndent(),
            todayDate = "2026-02-15",
        )

        assertEquals(3, details.scheduleInstallments.size)
        val first = details.scheduleInstallments[0]
        assertEquals("2026-01-01", first.dueDate)
        assertEquals("9321.31", first.payment?.toPlainString())
        assertEquals("7821.31", first.principal?.toPlainString())
        assertEquals("1500.00", first.interest?.toPlainString())
        assertEquals("92178.69", first.remainingBalance?.toPlainString())
        assertEquals(true, first.isPaid)

        val third = details.scheduleInstallments[2]
        assertEquals("2026-03-01", third.dueDate)
        assertEquals("76182.35", third.remainingBalance?.toPlainString())
        assertEquals(false, third.isPaid)
    }

    @Test
    fun parsesExactColumnsFromFiveColumnOpeningAndClosingLayout() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 100000.00
                Monthly EMI: 9321.31
                Tenure: 12 months
                1 01-01-2026 100000.00 9321.31 7821.31 1500.00 92178.69
                2 01-02-2026 92178.69 9321.31 7938.63 1382.68 84240.06
            """.trimIndent(),
            todayDate = "2026-02-15",
        )

        assertEquals(2, details.scheduleInstallments.size)
        assertEquals("9321.31", details.scheduleInstallments[0].payment?.toPlainString())
        assertEquals("7821.31", details.scheduleInstallments[0].principal?.toPlainString())
        assertEquals("1500.00", details.scheduleInstallments[0].interest?.toPlainString())
        assertEquals("92178.69", details.scheduleInstallments[0].remainingBalance?.toPlainString())
        assertEquals("84240.06", details.scheduleInstallments[1].remainingBalance?.toPlainString())
    }

    @Test
    fun parsesPrincipalInterestPaymentBalanceLayoutWithoutHeaders() {
        val details = EmiScheduleTextParser.parse(
            text = """
                Total Loan Amount: 100000.00
                Monthly EMI: 9321.31
                Tenure: 12 months
                1 01-01-2026 7821.31 1500.00 9321.31 92178.69
                2 01-02-2026 7938.63 1382.68 9321.31 84240.06
            """.trimIndent(),
            todayDate = "2026-02-15",
        )

        assertEquals(2, details.scheduleInstallments.size)
        assertEquals("7821.31", details.scheduleInstallments[0].principal?.toPlainString())
        assertEquals("1500.00", details.scheduleInstallments[0].interest?.toPlainString())
        assertEquals("9321.31", details.scheduleInstallments[0].payment?.toPlainString())
        assertEquals("92178.69", details.scheduleInstallments[0].remainingBalance?.toPlainString())
    }
}
