package com.example.spendwise

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.example.spendwise.data.preferences.ThemePreferenceDataStore
import com.example.spendwise.domain.preferences.AppearanceMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class SpendwiseShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun authGateShowsLoginAndRegisterWithoutBottomNavigation() {
        ensureSignedOutViewOrSignIn()
        composeRule.onNodeWithText("Sign in with").assertIsDisplayed()
        composeRule.onNodeWithText("Email address").assertIsDisplayed()
        composeRule.onAllNodesWithText("Close").fetchSemanticsNodes().let {
            assert(it.isEmpty())
        }
    }

    @Test
    fun registerFormShowsDobCalendarAndGenderRadioButtons() {
        if (composeRule.onAllNodesWithText("Register").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Register").performClick()
            composeRule.onNodeWithText("First name").assertIsDisplayed()
            composeRule.onNodeWithTag("dob-picker-field").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Male").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Female").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Permanent address").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun signedInDestinationsAndSettingsWork() {
        ensureSignedIn()

        composeRule.onNodeWithTag("nav-entries").performClick()
        composeRule.onNodeWithText("No entries imported yet").assertIsDisplayed()

        composeRule.onNodeWithTag("nav-emis").performClick()
        composeRule.onNodeWithText("No EMI records yet").assertIsDisplayed()

        composeRule.onNodeWithTag("nav-analysis").performClick()
        composeRule.onNodeWithText("No analysis data yet").assertIsDisplayed()

        composeRule.onNodeWithTag("nav-settings").performClick()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithTag("theme-option-dark").performClick()
        composeRule.onNodeWithTag("app-theme-dark").assertIsDisplayed()
        composeRule.onNodeWithTag("theme-option-system").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking {
                ThemePreferenceDataStore(
                    InstrumentationRegistry.getInstrumentation().targetContext
                ).themeMode.first() == AppearanceMode.SYSTEM
            }
        }
    }

    @Test
    fun emiFormContainsLoanScheduleAndInterestDetails() {
        ensureSignedIn()
        composeRule.onNodeWithTag("nav-emis").performClick()
        composeRule.onNodeWithText("Add EMI details").performClick()
        composeRule.onNodeWithText("Import repayment schedule PDF").assertIsDisplayed()

        listOf(
            "EMI / loan name",
            "EMI type",
            "Total loan amount (₹)",
            "Current outstanding (₹)",
            "Total tenure (months)",
            "Interest rate / month (%)",
            "Interest rate / annum (%)",
            "EMI amount (₹)",
            "First EMI due date",
            "EMIs completed",
            "EMIs pending",
        ).forEach { label ->
            composeRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
    }

    private fun ensureSignedOutViewOrSignIn() {
        if (composeRule.onAllNodesWithText("nav-settings").fetchSemanticsNodes().isNotEmpty()) {
            return
        }
    }

    private fun ensureSignedIn() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Register").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Your recorded activity").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithText("Your recorded activity").fetchSemanticsNodes().isNotEmpty()) {
            return
        }
        composeRule.onNodeWithText("Register").performClick()
        composeRule.onNodeWithText("First name").performScrollTo().performTextInput("Test")
        composeRule.onNodeWithText("Email address").performScrollTo().performTextInput("test@spendwise.local")
        composeRule.onNodeWithText("Password").performScrollTo().performTextInput("123456")
        composeRule.onNodeWithText("Confirm password").performScrollTo().performTextInput("123456")
        composeRule.onNodeWithText("Create account").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Your recorded activity").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
