package com.example.finvault

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.example.finvault.presentation.utils.ThemePreferenceDataStore
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.presentation.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class FinVaultShellTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun authGateShowsLoginAndRegisterWithoutBottomNavigation() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Sign in with").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithTag("nav-settings").fetchSemanticsNodes().isNotEmpty()
        }
        assumeTrue(
            "Device already has a signed-in session; skipping signed-out auth gate assertion.",
            composeRule.onAllNodesWithTag("nav-settings").fetchSemanticsNodes().isEmpty(),
        )
        composeRule.onNodeWithText("Sign in with").assertIsDisplayed()
        composeRule.onNodeWithText("Email address").assertIsDisplayed()
        composeRule.onAllNodesWithText("Close").fetchSemanticsNodes().let {
            assert(it.isEmpty())
        }
    }

    @Test
    fun registerFormShowsDobCalendarAndGenderRadioButtons() {
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Register").fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText("Your recorded activity").fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithText("Register").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("Register").performClick()
            scrollToLazyText("First name")
            composeRule.onNodeWithText("First name").assertIsDisplayed()
            composeRule.onNodeWithTag("dob-picker-field").performScrollTo().assertIsDisplayed()
            scrollToLazyText("Male")
            composeRule.onNodeWithText("Male").assertIsDisplayed()
            composeRule.onNodeWithText("Female").assertIsDisplayed()
            scrollToLazyText("Permanent address")
            composeRule.onNodeWithText("Permanent address").assertIsDisplayed()
        }
    }

    @Test
    fun signedInDestinationsAndSettingsWork() {
        ensureSignedIn()

        assert(composeRule.onAllNodesWithText("Ready to import").fetchSemanticsNodes().isEmpty())
        assert(composeRule.onAllNodesWithText("Empty").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("nav-entries").performClick()
        composeRule.onNodeWithText("No entries yet").assertIsDisplayed()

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

    private fun scrollToLazyText(text: String) {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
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
        scrollToLazyText("First name")
        composeRule.onNodeWithText("First name").performTextInput("Test")
        scrollToLazyText("Email address")
        composeRule.onNodeWithText("Email address").performTextInput("test@finvault.local")
        scrollToLazyText("Password")
        composeRule.onNodeWithText("Password").performTextInput("123456")
        scrollToLazyText("Confirm password")
        composeRule.onNodeWithText("Confirm password").performTextInput("123456")
        scrollToLazyText("Create account")
        composeRule.onNodeWithText("Create account").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Your recorded activity").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
