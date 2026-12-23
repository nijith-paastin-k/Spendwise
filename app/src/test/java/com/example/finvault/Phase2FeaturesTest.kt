package com.example.finvault

import com.example.finvault.presentation.utils.BackupErrorReason
import com.example.finvault.presentation.utils.FinVaultBackupException
import com.example.finvault.presentation.utils.FinVaultBackupManager
import com.example.finvault.presentation.utils.FinVaultBackupPayload
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.presentation.utils.EmiPlan
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.presentation.utils.FinVaultDataExporter
import com.example.finvault.domain.usecase.TransactionCategorizer
import java.math.BigDecimal
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class Phase2FeaturesTest {
    @Test
    fun categoryPreferencesManageCustomCategoriesAndMerchantRules() {
        var prefs = CategoryPreferences.DEFAULT
        prefs = prefs.addCustomCategory("Pets", ImportedTransactionType.DEBIT)
        prefs = prefs.addCustomCategory("  pets  ", ImportedTransactionType.DEBIT)
        assertEquals(listOf("Pets"), prefs.customDebitCategories)
        assertTrue("Pets" in prefs.allDebitCategories())

        prefs = prefs.addOrUpdateRule("vet clinic", "Pets", ImportedTransactionType.DEBIT)
        prefs = prefs.addOrUpdateRule("vet", "Health & Medical", ImportedTransactionType.DEBIT)
        assertEquals(
            "Pets",
            TransactionCategorizer.categorize(
                description = "Payment at Vet Clinic",
                type = ImportedTransactionType.DEBIT,
                preferences = prefs,
            ),
        )
        assertEquals(
            "Income",
            TransactionCategorizer.categorize(
                description = "Payment at Vet Clinic",
                type = ImportedTransactionType.CREDIT,
                preferences = prefs,
            ),
        )

        prefs = prefs.removeCustomCategory("Pets", ImportedTransactionType.DEBIT)
        assertTrue(prefs.customDebitCategories.isEmpty())
        assertTrue(prefs.merchantRules.none { it.category == "Pets" })
    }

    @Test
    fun dataExporterEscapesCsvFieldsAndBuildsSummary() {
        val transactions = listOf(
            ImportedTransaction(
                id = "1",
                date = "2026-12-01",
                description = "Cafe, \"North\" Branch",
                amount = BigDecimal("250.50"),
                type = ImportedTransactionType.DEBIT,
            ),
            ImportedTransaction(
                id = "2",
                date = "2026-12-02",
                description = "Salary",
                amount = BigDecimal("50000.00"),
                type = ImportedTransactionType.CREDIT,
            ),
        )
        val csv = FinVaultDataExporter.buildTransactionsCsv(transactions, CurrencyPreferences.DEFAULT)
        assertTrue(csv.startsWith("Date,Description,Category,Type,Amount,Currency"))
        assertTrue(csv.contains("\"Cafe, \"\"North\"\" Branch\""))
        assertTrue(csv.contains("2026-12-02,Salary,Salary,CREDIT,50000,INR"))

        val plans = listOf(
            EmiPlan(
                id = "emi-1",
                name = "Laptop Loan",
                lender = "HDFC Bank",
                monthlyAmount = BigDecimal("4500"),
                totalInstallments = 12,
                paidInstallments = 4,
                nextDueDate = "2026-12-15",
                notes = "Auto-debit, 15th",
            ),
        )
        val emiCsv = FinVaultDataExporter.buildEmiCsv(plans, CurrencyPreferences.DEFAULT)
        assertTrue(emiCsv.contains("Laptop Loan,HDFC Bank,4500,12,4,8,2026-12-15,ACTIVE,INR,\"Auto-debit, 15th\""))

        val summary = FinVaultDataExporter.buildReportSummary(transactions, plans)
        assertEquals(0, summary.totalIncome.compareTo(BigDecimal("50000")))
        assertEquals(0, summary.totalExpense.compareTo(BigDecimal("250.5")))
        assertEquals(0, summary.netMovement.compareTo(BigDecimal("49749.5")))
        assertEquals(1, summary.activeEmiCount)
        assertEquals(0, summary.totalMonthlyEmi.compareTo(BigDecimal("4500")))
    }

    @Test
    fun backupCryptoRoundTripsAndRejectsWrongPasswordOrTampering() {
        val manager = FinVaultBackupManager()
        val plaintext = "{\"transactions\":[{\"id\":\"1\",\"amount\":\"100\"}]}".toByteArray(Charsets.UTF_8)
        val envelope = manager.encryptBytes(plaintext, "secure-pass-123")

        val decrypted = manager.decryptBytes(envelope, "secure-pass-123")
        assertEquals(String(plaintext, Charsets.UTF_8), String(decrypted, Charsets.UTF_8))

        try {
            manager.decryptBytes(envelope, "wrong-password")
            fail("Expected WRONG_PASSWORD exception")
        } catch (exception: FinVaultBackupException) {
            assertEquals(BackupErrorReason.WRONG_PASSWORD, exception.reason)
        }

        val tamperedCiphertext = Base64.getDecoder().decode(envelope.ciphertextBase64).apply {
            this[0] = (this[0].toInt() xor 0xFF).toByte()
        }
        val tampered = envelope.copy(
            ciphertextBase64 = Base64.getEncoder().encodeToString(tamperedCiphertext),
        )
        try {
            manager.decryptBytes(tampered, "secure-pass-123")
            fail("Expected WRONG_PASSWORD exception on tampered ciphertext")
        } catch (exception: FinVaultBackupException) {
            assertEquals(BackupErrorReason.WRONG_PASSWORD, exception.reason)
        }

        try {
            manager.encryptBytes(plaintext, "123")
            fail("Expected PASSWORD_TOO_SHORT exception")
        } catch (exception: FinVaultBackupException) {
            assertEquals(BackupErrorReason.PASSWORD_TOO_SHORT, exception.reason)
        }
    }

    @Test
    fun backupPayloadIncludesBudgetPreferencesAndDefaultsSafely() {
        val budgets = BudgetPreferences(
            monthlyOverallBudget = BigDecimal("40000"),
            categoryBudgets = mapOf("Dining" to BigDecimal("5000")),
        )
        val payloadWithBudgets = FinVaultBackupPayload(
            transactions = emptyList(),
            sourceName = "statement.xlsx",
            emiPlans = emptyList(),
            categoryPreferences = CategoryPreferences.DEFAULT,
            paymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
            notificationPreferences = NotificationPreferences.DEFAULT,
            budgetPreferences = budgets,
        )
        val payloadDefault = FinVaultBackupPayload(
            transactions = emptyList(),
            sourceName = null,
            emiPlans = emptyList(),
            categoryPreferences = CategoryPreferences.DEFAULT,
            paymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
            notificationPreferences = NotificationPreferences.DEFAULT,
        )
        assertEquals(0, payloadWithBudgets.budgetPreferences.monthlyOverallBudget?.compareTo(BigDecimal("40000")))
        assertEquals(0, payloadWithBudgets.budgetPreferences.categoryBudgets["Dining"]?.compareTo(BigDecimal("5000")))
        assertEquals(BudgetPreferences.DEFAULT, payloadDefault.budgetPreferences)
    }
}
