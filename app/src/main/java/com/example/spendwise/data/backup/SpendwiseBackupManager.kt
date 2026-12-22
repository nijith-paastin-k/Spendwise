package com.example.spendwise.data.backup

import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.data.preferences.BudgetPreferenceDataStore
import com.example.spendwise.data.preferences.CategoryPreferenceDataStore
import com.example.spendwise.data.savings.SavingsGoalDataStore
import com.example.spendwise.data.wallet.WalletDataStore
import com.example.spendwise.data.workbook.TrackedBillsDataStore
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.preferences.AppearanceMode
import com.example.spendwise.domain.preferences.BudgetPreferences
import com.example.spendwise.domain.preferences.CategoryPreferences
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.preferences.NotificationPreferences
import com.example.spendwise.domain.preferences.NumberGroupingStyle
import com.example.spendwise.domain.preferences.PaymentMethodPreferences
import com.example.spendwise.domain.preferences.PaymentMethodType
import com.example.spendwise.domain.preferences.SupportedCurrency
import com.example.spendwise.domain.savings.SavingsGoal
import com.example.spendwise.domain.wallet.Wallet
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.TrackedBillState
import java.math.BigDecimal
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.io.encoding.Base64
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class SpendwiseBackupPayload(
    val transactions: List<ImportedTransaction>,
    val sourceName: String?,
    val emiPlans: List<EmiPlan>,
    val categoryPreferences: CategoryPreferences,
    val paymentMethodPreferences: PaymentMethodPreferences,
    val notificationPreferences: NotificationPreferences,
    val budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    val wallets: List<Wallet> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val trackedBillStates: Map<String, TrackedBillState> = emptyMap(),
    val currencyPreferences: CurrencyPreferences? = null,
    val themeMode: AppearanceMode? = null,
)

enum class BackupErrorReason {
    EMPTY_PASSWORD,
    PASSWORD_TOO_SHORT,
    INVALID_FORMAT,
    WRONG_PASSWORD,
    UNSUPPORTED_VERSION,
}

class SpendwiseBackupException(
    val reason: BackupErrorReason,
    cause: Throwable? = null,
) : Exception(reason.name, cause)

@Singleton
class SpendwiseBackupManager @Inject constructor() {
    fun createEncryptedBackup(payload: SpendwiseBackupPayload, password: String): String {
        validatePasswordForCreate(password)
        val plaintext = encodePayload(payload)
        return encryptJson(plaintext, password)
    }

    fun restoreEncryptedBackup(envelopeJson: String, password: String): SpendwiseBackupPayload {
        if (password.isBlank()) {
            throw SpendwiseBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        val plaintext = decryptJson(envelopeJson, password)
        return decodePayload(plaintext)
    }

    internal data class EncryptedEnvelope(
        val iterations: Int,
        val saltBase64: String,
        val ivBase64: String,
        val ciphertextBase64: String,
    )

    internal fun encryptBytes(plaintext: ByteArray, password: String): EncryptedEnvelope {
        validatePasswordForCreate(password)
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_LENGTH_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt, PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        val ciphertext = cipher.doFinal(plaintext)
        return EncryptedEnvelope(
            iterations = PBKDF2_ITERATIONS,
            saltBase64 = Base64.encode(salt),
            ivBase64 = Base64.encode(iv),
            ciphertextBase64 = Base64.encode(ciphertext),
        )
    }

    internal fun decryptBytes(envelope: EncryptedEnvelope, password: String): ByteArray {
        if (password.isBlank()) {
            throw SpendwiseBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        if (envelope.iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
            throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT)
        }
        val salt = runCatching { Base64.decode(envelope.saltBase64) }
            .getOrElse { error -> throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val iv = runCatching { Base64.decode(envelope.ivBase64) }
            .getOrElse { error -> throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val ciphertext = runCatching { Base64.decode(envelope.ciphertextBase64) }
            .getOrElse { error -> throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, error) }
        val key = deriveKey(password, salt, envelope.iterations)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        return try {
            cipher.doFinal(ciphertext)
        } catch (exception: AEADBadTagException) {
            AppLog.e("BACKUP MANAGER", "decryptBytes :: Wrong password or tampered backup", exception)
            throw SpendwiseBackupException(BackupErrorReason.WRONG_PASSWORD, exception)
        } catch (exception: Exception) {
            AppLog.e("BACKUP MANAGER", "decryptBytes :: Failed decrypting backup", exception)
            throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
    }

    internal fun encryptJson(plaintext: String, password: String): String {
        val envelope = encryptBytes(plaintext.toByteArray(Charsets.UTF_8), password)
        return JSONObject().apply {
            put("format", FORMAT_IDENTIFIER)
            put("version", BACKUP_VERSION)
            put("iterations", envelope.iterations)
            put("salt", envelope.saltBase64)
            put("iv", envelope.ivBase64)
            put("ciphertext", envelope.ciphertextBase64)
        }.toString()
    }

    internal fun decryptJson(envelopeJson: String, password: String): String {
        if (password.isBlank()) {
            throw SpendwiseBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        val json = try {
            JSONObject(envelopeJson)
        } catch (exception: JSONException) {
            AppLog.e("BACKUP MANAGER", "decryptJson :: Invalid backup envelope JSON", exception)
            throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
        if (json.optString("format") != FORMAT_IDENTIFIER) {
            throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT)
        }
        val version = json.optInt("version", -1)
        if (version !in MIN_SUPPORTED_BACKUP_VERSION..BACKUP_VERSION) {
            throw SpendwiseBackupException(BackupErrorReason.UNSUPPORTED_VERSION)
        }
        val envelope = EncryptedEnvelope(
            iterations = json.optInt("iterations", LEGACY_PBKDF2_ITERATIONS),
            saltBase64 = json.optString("salt"),
            ivBase64 = json.optString("iv"),
            ciphertextBase64 = json.optString("ciphertext"),
        )
        return String(decryptBytes(envelope, password), Charsets.UTF_8)
    }

    internal fun encodePayload(payload: SpendwiseBackupPayload): String {
        val transactionsArray = JSONArray()
        payload.transactions.forEach { tx ->
            transactionsArray.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("date", tx.date)
                    put("description", tx.description)
                    put("amount", tx.amount.toPlainString())
                    put("type", tx.type.name)
                    if (tx.notes.isNotBlank()) put("notes", tx.notes)
                    if (tx.tags.isNotEmpty()) put("tags", JSONArray(tx.tags))
                    tx.paymentMethod?.takeIf { it.isNotBlank() }?.let { put("paymentMethod", it) }
                    tx.categoryOverride?.takeIf { it.isNotBlank() }?.let { put("categoryOverride", it) }
                    tx.walletId?.takeIf { it.isNotBlank() }?.let { put("walletId", it) }
                },
            )
        }
        val emiArray = JSONArray()
        payload.emiPlans.forEach { plan ->
            emiArray.put(
                JSONObject().apply {
                    put("id", plan.id)
                    put("name", plan.name)
                    put("lender", plan.lender)
                    put("monthlyAmount", plan.monthlyAmount.toPlainString())
                    put("totalInstallments", plan.totalInstallments)
                    put("paidInstallments", plan.paidInstallments)
                    put("nextDueDate", plan.nextDueDate)
                    put("notes", plan.notes)
                    put("emiType", plan.emiType)
                    put("totalLoanAmount", plan.totalLoanAmount.toPlainString())
                    put("currentOutstanding", plan.currentOutstanding.toPlainString())
                    put("interestRatePerMonth", plan.interestRatePerMonth.toPlainString())
                    put("interestRatePerAnnum", plan.interestRatePerAnnum.toPlainString())
                    put("startedDate", plan.startedDate)
                    put("scheduleDocumentId", plan.scheduleDocumentId)
                    put("scheduleDocumentName", plan.scheduleDocumentName)
                    if (plan.scheduleInstallments.isNotEmpty()) {
                        put(
                            "scheduleInstallments",
                            com.example.spendwise.data.emi.LocalEmiDataStore.encodeScheduleInstallments(
                                plan.scheduleInstallments,
                            ),
                        )
                    }
                },
            )
        }
        val paymentMethodsObject = JSONObject().apply {
            put(
                "enabled",
                JSONArray(payload.paymentMethodPreferences.enabledMethods.map { it.name }),
            )
            put("default", payload.paymentMethodPreferences.defaultMethod.name)
        }
        val notificationsArray = JSONArray(
            payload.notificationPreferences.enabledCategories.map { it.name },
        )
        return JSONObject().apply {
            if (!payload.sourceName.isNullOrBlank()) {
                put("sourceName", payload.sourceName)
            }
            put("transactions", transactionsArray)
            put("emiPlans", emiArray)
            put("categoryPreferences", CategoryPreferenceDataStore.encodePreferences(payload.categoryPreferences))
            put("budgetPreferences", BudgetPreferenceDataStore.encodePreferences(payload.budgetPreferences))
            put("paymentMethods", paymentMethodsObject)
            put("notificationCategories", notificationsArray)
            if (payload.wallets.isNotEmpty()) {
                put("wallets", WalletDataStore.encodeWallets(payload.wallets))
            }
            if (payload.savingsGoals.isNotEmpty()) {
                put("savingsGoals", SavingsGoalDataStore.encodeGoals(payload.savingsGoals))
            }
            if (payload.trackedBillStates.isNotEmpty()) {
                put("trackedBillStates", TrackedBillsDataStore.encodeStates(payload.trackedBillStates))
            }
            payload.currencyPreferences?.let { currency ->
                put(
                    "currencyPreferences",
                    JSONObject().apply {
                        put("currencyCode", currency.currency.code)
                        put("baseCurrencyCode", currency.baseCurrency.code)
                        put("groupingStyle", currency.groupingStyle.name)
                        put("showDecimals", currency.showDecimals)
                        put("compactSummaries", currency.compactSummaries)
                        put("convertAmounts", currency.convertAmounts)
                    },
                )
            }
            payload.themeMode?.let { mode ->
                put("themeMode", mode.name)
            }
        }.toString()
    }

    internal fun decodePayload(plaintext: String): SpendwiseBackupPayload {
        val root = try {
            JSONObject(plaintext)
        } catch (exception: JSONException) {
            AppLog.e("BACKUP MANAGER", "decodePayload :: Invalid backup payload JSON", exception)
            throw SpendwiseBackupException(BackupErrorReason.INVALID_FORMAT, exception)
        }
        val sourceName = root.optString("sourceName").takeIf { it.isNotBlank() }
        val transactionsArray = root.optJSONArray("transactions") ?: JSONArray()
        val transactions = buildList {
            for (index in 0 until transactionsArray.length()) {
                val obj = transactionsArray.optJSONObject(index) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val date = obj.optString("date").takeIf { it.isNotBlank() } ?: continue
                val description = obj.optString("description")
                val amount = obj.optString("amount").toBigDecimalOrNull() ?: continue
                val type = runCatching {
                    ImportedTransactionType.valueOf(obj.optString("type"))
                }.getOrNull() ?: continue
                val notes = obj.optString("notes")
                val tagsArray = obj.optJSONArray("tags")
                val tags = if (tagsArray != null) {
                    buildList {
                        for (tagIndex in 0 until tagsArray.length()) {
                            tagsArray.optString(tagIndex).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                } else {
                    emptyList()
                }
                val paymentMethod = obj.optString("paymentMethod").takeIf { it.isNotBlank() }
                val categoryOverride = obj.optString("categoryOverride").takeIf { it.isNotBlank() }
                val walletId = obj.optString("walletId").takeIf { it.isNotBlank() }
                add(
                    ImportedTransaction(
                        id = id,
                        date = date,
                        description = description,
                        amount = amount,
                        type = type,
                        notes = notes,
                        tags = tags,
                        paymentMethod = paymentMethod,
                        categoryOverride = categoryOverride,
                        walletId = walletId,
                    ),
                )
            }
        }
        val emiArray = root.optJSONArray("emiPlans") ?: JSONArray()
        val emiPlans = buildList {
            for (index in 0 until emiArray.length()) {
                val obj = emiArray.optJSONObject(index) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                val monthly = obj.optString("monthlyAmount").toBigDecimalOrNull() ?: continue
                add(
                    EmiPlan(
                        id = id,
                        name = name,
                        lender = obj.optString("lender"),
                        monthlyAmount = monthly,
                        totalInstallments = obj.optInt("totalInstallments", 0),
                        paidInstallments = obj.optInt("paidInstallments", 0),
                        nextDueDate = obj.optString("nextDueDate"),
                        notes = obj.optString("notes"),
                        emiType = obj.optString("emiType"),
                        totalLoanAmount = obj.optString("totalLoanAmount").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        currentOutstanding = obj.optString("currentOutstanding").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        interestRatePerMonth = obj.optString("interestRatePerMonth").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        interestRatePerAnnum = obj.optString("interestRatePerAnnum").toBigDecimalOrNull() ?: BigDecimal.ZERO,
                        startedDate = obj.optString("startedDate"),
                        scheduleInstallments = com.example.spendwise.data.emi.LocalEmiDataStore.decodeScheduleInstallments(
                            obj.optJSONArray("scheduleInstallments"),
                        ),
                        scheduleDocumentId = obj.optString("scheduleDocumentId"),
                        scheduleDocumentName = obj.optString("scheduleDocumentName"),
                    ),
                )
            }
        }
        val categoryPrefs = CategoryPreferenceDataStore.decodePreferences(
            root.optString("categoryPreferences").takeIf { it.isNotBlank() },
        )
        val budgetPrefs = BudgetPreferenceDataStore.decodePreferences(
            root.optString("budgetPreferences").takeIf { it.isNotBlank() },
        )
        val paymentObj = root.optJSONObject("paymentMethods")
        val enabledMethods = paymentObj?.optJSONArray("enabled")?.let { arr ->
            buildSet {
                for (index in 0 until arr.length()) {
                    PaymentMethodType.fromStored(arr.optString(index))?.let(::add)
                }
            }
        }.orEmpty().ifEmpty { PaymentMethodType.entries.toSet() }
        val defaultMethod = PaymentMethodType.fromStored(paymentObj?.optString("default"))
            ?.takeIf { it in enabledMethods }
            ?: PaymentMethodType.entries.first { it in enabledMethods }
        val paymentPrefs = PaymentMethodPreferences(
            enabledMethods = enabledMethods,
            defaultMethod = defaultMethod,
        )
        val notifArray = root.optJSONArray("notificationCategories")
        val enabledCategories = if (notifArray != null) {
            buildSet {
                for (index in 0 until notifArray.length()) {
                    NotificationCategory.fromStored(notifArray.optString(index))?.let(::add)
                }
            }
        } else {
            NotificationCategory.entries.toSet()
        }
        val notificationPrefs = NotificationPreferences(enabledCategories = enabledCategories)
        val wallets = WalletDataStore.decodeWallets(
            root.optString("wallets").takeIf { it.isNotBlank() },
        )
        val savingsGoals = SavingsGoalDataStore.decodeGoals(
            root.optString("savingsGoals").takeIf { it.isNotBlank() },
        )
        val trackedBillStates = TrackedBillsDataStore.decodeStates(
            root.optString("trackedBillStates").takeIf { it.isNotBlank() },
        )
        val currencyPreferences = root.optJSONObject("currencyPreferences")?.let { currencyObj ->
            val currency = SupportedCurrency.fromCode(currencyObj.optString("currencyCode"))
            val baseCurrency = SupportedCurrency.fromCode(currencyObj.optString("baseCurrencyCode"))
            val grouping = NumberGroupingStyle.fromStored(currencyObj.optString("groupingStyle"))
                ?: currency.defaultGrouping
            CurrencyPreferences(
                currency = currency,
                groupingStyle = grouping,
                showDecimals = currencyObj.optBoolean("showDecimals", true),
                compactSummaries = currencyObj.optBoolean("compactSummaries", false),
                baseCurrency = baseCurrency,
                convertAmounts = currencyObj.optBoolean("convertAmounts", true),
            )
        }
        val themeMode = root.optString("themeMode")
            .takeIf { it.isNotBlank() }
            ?.let { raw -> AppearanceMode.entries.firstOrNull { it.name == raw } }

        return SpendwiseBackupPayload(
            transactions = transactions,
            sourceName = sourceName,
            emiPlans = emiPlans,
            categoryPreferences = categoryPrefs,
            paymentMethodPreferences = paymentPrefs,
            notificationPreferences = notificationPrefs,
            budgetPreferences = budgetPrefs,
            wallets = wallets,
            savingsGoals = savingsGoals,
            trackedBillStates = trackedBillStates,
            currencyPreferences = currencyPreferences,
            themeMode = themeMode,
        )
    }

    private fun validatePasswordForCreate(password: String) {
        if (password.isBlank()) {
            throw SpendwiseBackupException(BackupErrorReason.EMPTY_PASSWORD)
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            throw SpendwiseBackupException(BackupErrorReason.PASSWORD_TOO_SHORT)
        }
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        val factory = SecretKeyFactory.getInstance(KEY_DERIVATION_ALGORITHM)
        val encoded = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(encoded, "AES")
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val BACKUP_VERSION = 2
        private const val MIN_SUPPORTED_BACKUP_VERSION = 1
        private const val FORMAT_IDENTIFIER = "spendwise-backup"
        @Suppress("SpellCheckingInspection")
        private const val PBKDF2_ITERATIONS = 600_000
        private const val LEGACY_PBKDF2_ITERATIONS = 120_000
        private const val MIN_ITERATIONS = 10_000
        private const val MAX_ITERATIONS = 1_000_000
        private const val SALT_LENGTH_BYTES = 16
        private const val IV_LENGTH_BYTES = 12
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        @Suppress("SpellCheckingInspection")
        private const val KEY_DERIVATION_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
