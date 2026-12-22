package com.example.spendwise

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.workbook.PeriodSummary
import com.example.spendwise.ui.analysis.MonthlyIncomeExpenseBarChart
import com.example.spendwise.ui.emi.EmiScheduleSimulatorSheet
import com.example.spendwise.ui.lock.AppLockOverlay
import com.example.spendwise.ui.theme.SpendwiseTheme
import com.example.spendwise.ui.theme.ThemeMode
import java.math.BigDecimal
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class Phase4UiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appLockOverlayShowsErrorOnWrongPin() {
        var unlocked = false
        composeRule.setContent {
            SpendwiseTheme(mode = ThemeMode.LIGHT) {
                AppLockOverlay(
                    useBiometric = false,
                    onVerifyPin = { candidate -> candidate == "4321" },
                    onUnlocked = { unlocked = true },
                )
            }
        }

        composeRule.onNodeWithTag("app-lock-pin-input").performTextInput("0000")
        composeRule.onNodeWithTag("app-lock-unlock-button").performClick()
        composeRule.onNodeWithTag("app-lock-error-text").assertIsDisplayed()
        assertFalse(unlocked)
    }

    @Test
    fun appLockOverlayUnlocksOnCorrectPin() {
        var unlocked = false
        composeRule.setContent {
            SpendwiseTheme(mode = ThemeMode.LIGHT) {
                AppLockOverlay(
                    useBiometric = false,
                    onVerifyPin = { candidate -> candidate == "4321" },
                    onUnlocked = { unlocked = true },
                )
            }
        }

        composeRule.onNodeWithTag("app-lock-pin-input").performTextInput("4321")
        composeRule.onNodeWithTag("app-lock-unlock-button").performClick()
        assertTrue(unlocked)
    }

    @Test
    fun monthlyBarChartUpdatesInspectedMonthOnTap() {
        val months = listOf(
            PeriodSummary(
                key = "2026-10",
                label = "Oct 2026",
                income = BigDecimal("50000"),
                expense = BigDecimal("20000"),
                incomeFormatted = "₹50,000",
                expenseFormatted = "₹20,000",
                netMovementFormatted = "₹30,000",
                incomeCount = 1,
                expenseCount = 4,
            ),
            PeriodSummary(
                key = "2026-11",
                label = "Nov 2026",
                income = BigDecimal("52000"),
                expense = BigDecimal("25000"),
                incomeFormatted = "₹52,000",
                expenseFormatted = "₹25,000",
                netMovementFormatted = "₹27,000",
                incomeCount = 1,
                expenseCount = 5,
            ),
        )
        composeRule.setContent {
            SpendwiseTheme(mode = ThemeMode.LIGHT) {
                MonthlyIncomeExpenseBarChart(monthlySummaries = months)
            }
        }

        composeRule.onNodeWithText("Oct").performClick()
        composeRule.onNodeWithText("Oct 2026", substring = true).assertIsDisplayed()
    }

    @Test
    fun emiScheduleSimulatorSheetDisplaysPlanAndSchedule() {
        val plan = EmiPlan(
            id = "test-plan",
            name = "Laptop Loan",
            lender = "Bank",
            monthlyAmount = BigDecimal("5000"),
            totalInstallments = 12,
            paidInstallments = 2,
            nextDueDate = "2027-01-01",
            notes = "",
            totalLoanAmount = BigDecimal("60000"),
            startedDate = "2026-11-01",
        )
        composeRule.setContent {
            SpendwiseTheme(mode = ThemeMode.LIGHT) {
                EmiScheduleSimulatorSheet(
                    plan = plan,
                    currencyPreferences = CurrencyPreferences.DEFAULT,
                )
            }
        }

        composeRule.onNodeWithText("Laptop Loan").assertIsDisplayed()
        composeRule.onNodeWithText("Prepayment simulator").assertIsDisplayed()
        composeRule.onNodeWithText("Repayment schedule").assertIsDisplayed()
    }
}
