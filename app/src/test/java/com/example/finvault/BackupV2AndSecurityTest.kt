package com.example.finvault

import com.example.finvault.presentation.utils.FinVaultSystemNotifier
import com.example.finvault.presentation.utils.PasswordHasher
import com.example.finvault.presentation.utils.BackupErrorReason
import com.example.finvault.presentation.utils.FinVaultBackupException
import com.example.finvault.presentation.utils.FinVaultBackupManager
import com.example.finvault.presentation.utils.FinVaultBackupPayload
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.presentation.utils.NumberGroupingStyle
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.presentation.utils.SupportedCurrency
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletType
import java.math.BigDecimal
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupV2AndSecurityTest {

    @Test
    fun backupV2EncryptsWith600kIterationsAndRejectsWrongPassword() {
        val manager = FinVaultBackupManager()
        val plaintext = """{"wallets":[{"id":"w1"}],"savingsGoals":[{"id":"g1"}]}""".toByteArray()

        val envelope = manager.encryptBytes(plaintext, "strongPass!1")
        assertEquals(600_000, envelope.iterations)

        val decrypted = manager.decryptBytes(envelope, "strongPass!1")
        assertEquals(String(plaintext), String(decrypted))

        val error = try {
            manager.decryptBytes(envelope, "wrongPass!1")
            null
        } catch (exception: FinVaultBackupException) {
            exception.reason
        }
        assertEquals(BackupErrorReason.WRONG_PASSWORD, error)
    }

    @Test
    fun backupV2PayloadCarriesAllNewDomainsAndDefaultsSafely() {
        assertEquals(2, FinVaultBackupManager.BACKUP_VERSION)
        val payload = FinVaultBackupPayload(
            transactions = emptyList(),
            sourceName = "statement.csv",
            emiPlans = emptyList(),
            categoryPreferences = CategoryPreferences.DEFAULT,
            paymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
            notificationPreferences = NotificationPreferences.DEFAULT,
            wallets = listOf(Wallet("w1", "Main Bank", WalletType.BANK, BigDecimal("12000"))),
            savingsGoals = listOf(SavingsGoal("g1", "Vacation", BigDecimal("80000"), BigDecimal("25000"))),
            trackedBillStates = mapOf(
                "netflix" to TrackedBillState("netflix", TrackedBillStatus.PAID, "2026-12-05"),
            ),
            currencyPreferences = CurrencyPreferences(
                currency = SupportedCurrency.USD,
                groupingStyle = NumberGroupingStyle.INTERNATIONAL,
                showDecimals = false,
                compactSummaries = true,
                baseCurrency = SupportedCurrency.INR,
                convertAmounts = true,
            ),
            themeMode = AppearanceMode.DARK,
        )
        assertEquals(1, payload.wallets.size)
        assertEquals(1, payload.savingsGoals.size)
        assertEquals(TrackedBillStatus.PAID, payload.trackedBillStates["netflix"]?.status)
        assertEquals(SupportedCurrency.USD, payload.currencyPreferences?.currency)
        assertEquals(AppearanceMode.DARK, payload.themeMode)
    }

    @Test
    fun passwordHasherSupportsVersionedAndLegacyTwoPartHashes() {
        val modern = PasswordHasher.hash("myPass99")
        assertEquals(3, modern.split(":").size)
        assertTrue(modern.startsWith("600000:"))
        assertTrue(PasswordHasher.verify("myPass99", modern))
        assertFalse(PasswordHasher.verify("wrong", modern))

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val spec = PBEKeySpec("legacyPin".toCharArray(), salt, 120_000, 256)
        val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        val legacy = "${salt.joinToString("") { "%02x".format(it) }}:${derived.joinToString("") { "%02x".format(it) }}"

        assertTrue(PasswordHasher.verify("legacyPin", legacy))
        assertFalse(PasswordHasher.verify("otherPin", legacy))
    }

    @Test
    fun systemNotifierRoutesDistinctChannelsByMessagePrefix() {
        assertEquals(
            FinVaultSystemNotifier.CHANNEL_ID_BUDGET_ALERTS,
            FinVaultSystemNotifier.channelIdFor("budget_alert_2026-12_overall_80"),
        )
        assertEquals(
            FinVaultSystemNotifier.CHANNEL_ID_EMI_REMINDERS,
            FinVaultSystemNotifier.channelIdFor("emi_due_today_plan1_2026-12-22"),
        )
        assertEquals(
            FinVaultSystemNotifier.CHANNEL_ID_BILLS_DUE,
            FinVaultSystemNotifier.channelIdFor("bill_netflix_2026-12-25"),
        )
        assertEquals(
            FinVaultSystemNotifier.CHANNEL_ID_WEEKLY_DIGEST,
            FinVaultSystemNotifier.channelIdFor("digest_2026_w51"),
        )
    }
}
