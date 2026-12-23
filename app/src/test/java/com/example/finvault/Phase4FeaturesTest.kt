package com.example.finvault

import com.example.finvault.presentation.utils.ExchangeRateRefreshWorker
import com.example.finvault.presentation.utils.PasswordHasher
import com.example.finvault.presentation.utils.AccountScopeKey
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppLockTimeout
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.presentation.utils.AdaptiveLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4FeaturesTest {
    @Test
    fun appLockValidatesPinsHashesAndTimeouts() {
        assertFalse(AppLockPreferences.isValidPin("123"))
        assertFalse(AppLockPreferences.isValidPin("1234567"))
        assertFalse(AppLockPreferences.isValidPin("12a4"))
        assertTrue(AppLockPreferences.isValidPin("1234"))
        assertTrue(AppLockPreferences.isValidPin("123456"))

        val hash = PasswordHasher.hash("4829")
        assertTrue(PasswordHasher.verify("4829", hash))
        assertFalse(PasswordHasher.verify("9999", hash))

        val prefsImmediate = AppLockPreferences(
            isEnabled = true,
            pinHash = hash,
            autoLockTimeoutSeconds = AppLockTimeout.IMMEDIATE.seconds,
        )
        assertTrue(prefsImmediate.isActive)
        assertTrue(prefsImmediate.shouldLockAfterBackground(1_000L, 1_000L))
        assertFalse(prefsImmediate.shouldLockAfterBackground(null, 5_000L))

        val prefsOneMin = prefsImmediate.copy(autoLockTimeoutSeconds = AppLockTimeout.ONE_MINUTE.seconds)
        assertFalse(prefsOneMin.shouldLockAfterBackground(1_000L, 30_000L))
        assertTrue(prefsOneMin.shouldLockAfterBackground(1_000L, 62_000L))
    }

    @Test
    fun accountScopeKeySanitizesAndSeparatesAccounts() {
        assertNull(AccountScopeKey.sanitize(null))
        assertNull(AccountScopeKey.sanitize("   "))

        val alice = AccountScopeKey.sanitize("User.Alice@Example.com")
        val bob = AccountScopeKey.sanitize("User.Bob@Example.com")
        assertEquals("user_alice_example_com", alice)
        assertEquals("user_bob_example_com", bob)
        assertNotEquals(
            AccountScopeKey.scopedPreferenceKey("emi_plans_json", alice),
            AccountScopeKey.scopedPreferenceKey("emi_plans_json", bob),
        )
        assertEquals(
            "imported_session_user_alice_example_com.json",
            AccountScopeKey.scopedFileName("imported_session", "json", alice),
        )
    }

    @Test
    fun exchangeRateRefreshDetectsStaleOrMissingSnapshots() {
        val disabled = CurrencyPreferences.DEFAULT.copy(convertAmounts = false)
        assertFalse(ExchangeRateRefreshWorker.shouldRefreshRates(disabled, 100_000L))

        val emptyRates = CurrencyPreferences.DEFAULT.copy(
            convertAmounts = true,
            exchangeRates = emptyMap(),
            ratesUpdatedAtMillis = null,
        )
        assertTrue(ExchangeRateRefreshWorker.shouldRefreshRates(emptyRates, 100_000L))

        val now = 1_000_000_000L
        val fresh = emptyRates.copy(
            exchangeRates = mapOf("USD" to 0.012),
            ratesUpdatedAtMillis = now - 60_000L,
        )
        assertFalse(ExchangeRateRefreshWorker.shouldRefreshRates(fresh, now))

        val stale = fresh.copy(
            ratesUpdatedAtMillis = now - ExchangeRateRefreshWorker.STALE_AFTER_MILLIS - 1L,
        )
        assertTrue(ExchangeRateRefreshWorker.shouldRefreshRates(stale, now))
    }

    @Test
    fun adaptiveLayoutDetectsTabletBreakpoint() {
        assertFalse(AdaptiveLayout.isExpandedWidth(360))
        assertFalse(AdaptiveLayout.isExpandedWidth(599))
        assertTrue(AdaptiveLayout.isExpandedWidth(600))
        assertTrue(AdaptiveLayout.isExpandedWidth(1024))
    }

    @Test
    fun legacyMigrationOwnerPreventsCrossAccountLeak() {
        assertTrue(AccountScopeKey.shouldReadLegacyValue(null, "alice@example.com"))
        assertTrue(AccountScopeKey.shouldReadLegacyValue("alice@example.com", "Alice@Example.com"))
        assertFalse(AccountScopeKey.shouldReadLegacyValue("alice@example.com", "bob@example.com"))
        assertFalse(AccountScopeKey.shouldReadLegacyValue(null, null))
    }

    @Test
    fun appLockRemainingLockoutSecondsRoundsUpAndClampsAtZero() {
        assertEquals(30, AppLockPreferences.remainingLockoutSeconds(30_000L, 0L))
        assertEquals(1, AppLockPreferences.remainingLockoutSeconds(30_000L, 29_001L))
        assertEquals(0, AppLockPreferences.remainingLockoutSeconds(30_000L, 30_000L))
        assertEquals(0, AppLockPreferences.remainingLockoutSeconds(30_000L, 45_000L))
    }
}
