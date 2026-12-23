package com.example.finvault.presentation.utils

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import com.example.finvault.domain.model.AppLockPreferenceRepository
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthException
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.BudgetPreferenceRepository
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferenceRepository
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CategoryRuleOverride
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.LocalLoginCredentialType
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.NotificationPreferenceRepository
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PasswordResetChallenge
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.PaymentMethodPreferenceRepository
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.PaymentMethodType
import com.example.finvault.domain.model.RegistrationRequest
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.SavingsGoalRepository
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.TrackedBillsRepository
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.domain.model.VaultDocument
import com.example.finvault.domain.model.VaultDocumentRepository
import com.example.finvault.domain.model.VaultDocumentType
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletRepository
import com.example.finvault.domain.model.WalletType
import com.example.finvault.domain.repository.ThemePreferenceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// --- EncryptedVaultDocumentStore ---

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class EncryptedVaultDocumentStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : VaultDocumentRepository {
    private val vaultDir = File(context.filesDir, VAULT_DIRECTORY)
    private val fileMutex = Mutex()
    private val refreshTick = MutableStateFlow(0L)

    override val documents: Flow<List<VaultDocument>> =
        combine(authRepository.currentAccount, refreshTick) { account, _ -> account }
            .flatMapLatest { account ->
                val accountId = AccountScopeKey.sanitize(account?.id)
                if (accountId == null) {
                    flowOf(emptyList())
                } else {
                    flow {
                        emit(readDocumentsForAccount(accountId))
                    }
                }
            }

    override suspend fun saveDocument(document: VaultDocument) {
        updateDocuments { current ->
            val index = current.indexOfFirst { it.id == document.id }
            val stamped = document.copy(updatedAtMillis = System.currentTimeMillis())
            if (index >= 0) {
                current.toMutableList().apply { set(index, stamped) }
            } else {
                listOf(stamped) + current
            }.sortedByDescending(VaultDocument::updatedAtMillis)
        }
    }

    override suspend fun deleteDocument(documentId: String) {
        updateDocuments { current -> current.filterNot { it.id == documentId } }
    }

    private suspend fun updateDocuments(transform: (List<VaultDocument>) -> List<VaultDocument>) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                val updated = transform(readDocumentsLocked(accountId))
                writeDocumentsLocked(accountId, updated)
            }
        }
        refreshTick.value += 1L
    }

    private suspend fun readDocumentsForAccount(accountId: String): List<VaultDocument> =
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                readDocumentsLocked(accountId)
            }
        }

    private fun readDocumentsLocked(accountId: String): List<VaultDocument> {
        val file = fileFor(accountId)
        if (!file.exists()) return emptyList()
        return try {
            val payload = file.readBytes()
            if (payload.size <= GCM_IV_BYTES) return emptyList()
            val iv = payload.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_BYTES, payload.size)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
                init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            }
            val plaintext = cipher.doFinal(ciphertext)
            decodeDocuments(String(plaintext, Charsets.UTF_8))
                .sortedByDescending(VaultDocument::updatedAtMillis)
        } catch (exception: GeneralSecurityException) {
            AppLog.e(TAG, "readDocumentsLocked :: Decryption failed", exception)
            emptyList()
        } catch (exception: IOException) {
            AppLog.e(TAG, "readDocumentsLocked :: Read failed", exception)
            emptyList()
        }
    }

    private fun writeDocumentsLocked(accountId: String, documents: List<VaultDocument>) {
        if (!vaultDir.exists() && !vaultDir.mkdirs()) {
            throw IOException("Unable to create document vault storage directory.")
        }
        val target = fileFor(accountId)
        if (documents.isEmpty()) {
            if (target.exists()) target.delete()
            return
        }
        val plaintext = encodeDocuments(documents).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        }
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)

        val tempFile = File(vaultDir, "${accountId}.enc.tmp")
        tempFile.writeBytes(combined)
        if (target.exists()) target.delete()
        if (!tempFile.renameTo(target)) {
            target.writeBytes(combined)
            tempFile.delete()
        }
    }

    private fun fileFor(accountId: String): File = File(vaultDir, "$accountId.enc")

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val TAG = "DOCUMENT VAULT"
        private const val VAULT_DIRECTORY = "document_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "finvault_document_vault_key_v1"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128

        fun encodeDocuments(documents: List<VaultDocument>): String {
            val array = JSONArray()
            documents.forEach { doc ->
                array.put(
                    JSONObject().apply {
                        put("id", doc.id)
                        put("type", doc.type.name)
                        put("title", doc.title)
                        put("holderName", doc.holderName)
                        put("documentNumber", doc.documentNumber)
                        put("secondaryLabel", doc.secondaryLabel)
                        put("issueOrDob", doc.issueOrDob)
                        put("expiryDate", doc.expiryDate)
                        put("networkOrVariant", doc.networkOrVariant)
                        put("notes", doc.notes)
                        put("ifscCode", doc.ifscCode)
                        put("branchName", doc.branchName)
                        put("upiId", doc.upiId)
                        put("customerId", doc.customerId)
                        put("updatedAtMillis", doc.updatedAtMillis)
                    },
                )
            }
            return array.toString()
        }

        fun decodeDocuments(raw: String?): List<VaultDocument> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val obj = array.optJSONObject(index) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        add(
                            VaultDocument(
                                id = id,
                                type = VaultDocumentType.fromNameOrDefault(obj.optString("type")),
                                title = obj.optString("title"),
                                holderName = obj.optString("holderName"),
                                documentNumber = obj.optString("documentNumber"),
                                secondaryLabel = obj.optString("secondaryLabel"),
                                issueOrDob = obj.optString("issueOrDob"),
                                expiryDate = obj.optString("expiryDate"),
                                networkOrVariant = obj.optString("networkOrVariant"),
                                notes = obj.optString("notes"),
                                ifscCode = obj.optString("ifscCode"),
                                branchName = obj.optString("branchName"),
                                upiId = obj.optString("upiId"),
                                customerId = obj.optString("customerId"),
                                updatedAtMillis = obj.optLong("updatedAtMillis", 0L),
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeDocuments :: Corrupt vault payload", exception)
                emptyList()
            }
        }
    }
}

// --- FeatureDataStores ---

private val Context.emiDataStore by preferencesDataStore(name = "emi_store")
private val Context.notificationMessagesDataStore by preferencesDataStore(name = "notification_messages")

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LocalEmiDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : EmiRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.emiDataStore

    override val plans: Flow<List<EmiPlan>> = authRepository.currentAccount.flatMapLatest { account ->
        if (account == null) {
            flowOf(emptyList())
        } else {
            val key = scopedKeyFor(account.id)
            dataStore.data.map { preferences ->
                readWithLegacyMigration(preferences, key, account.id)
            }
        }
    }

    override suspend fun savePlan(plan: EmiPlan) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = readWithLegacyMigration(preferences, key, accountId).toMutableList()
            val existingIndex = current.indexOfFirst { it.id == plan.id }
            if (existingIndex >= 0) {
                current[existingIndex] = plan
            } else {
                current.add(0, plan)
            }
            preferences[key] = encodePlans(current)
            claimLegacyOwner(preferences, accountId)
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun replaceAllPlans(plans: List<EmiPlan>) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            preferences[key] = encodePlans(plans)
            claimLegacyOwner(preferences, accountId)
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun deletePlan(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val updated = readWithLegacyMigration(preferences, key, accountId).filterNot { it.id == id }
            preferences[key] = encodePlans(updated)
            claimLegacyOwner(preferences, accountId)
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun markInstallmentPaid(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val updated = readWithLegacyMigration(preferences, key, accountId).map { plan ->
                if (plan.id == id && plan.paidInstallments < plan.totalInstallments) {
                    val completedInstallments = plan.paidInstallments + 1
                    plan.copy(
                        paidInstallments = completedInstallments,
                        nextDueDate = plan.nextDueDateFor(completedInstallments),
                    )
                } else {
                    plan
                }
            }
            preferences[key] = encodePlans(updated)
            claimLegacyOwner(preferences, accountId)
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    private fun readWithLegacyMigration(
        preferences: Preferences,
        scopedKey: Preferences.Key<String>,
        accountId: String,
    ): List<EmiPlan> {
        val scopedRaw = preferences[scopedKey]
        if (scopedRaw != null) return decodePlans(scopedRaw)
        val allowLegacy = AccountScopeKey.shouldReadLegacyValue(
            legacyOwner = preferences[LEGACY_OWNER_KEY],
            accountId = accountId,
        )
        return if (allowLegacy) decodePlans(preferences[LEGACY_PLANS_JSON_KEY]) else emptyList()
    }

    private fun claimLegacyOwner(
        preferences: MutablePreferences,
        accountId: String,
    ) {
        if (preferences[LEGACY_OWNER_KEY] == null) {
            preferences[LEGACY_OWNER_KEY] = accountId
        }
        if (AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)) {
            preferences.remove(LEGACY_PLANS_JSON_KEY)
        }
    }

    private fun encodePlans(plans: List<EmiPlan>): String {
        val array = JSONArray()
        plans.forEach { plan ->
            array.put(
                JSONObject().apply {
                    put("id", plan.id)
                    put("name", plan.name)
                    put("emiType", plan.emiType)
                    put("lender", plan.lender)
                    put("totalLoanAmount", plan.totalLoanAmount.toPlainString())
                    put("currentOutstanding", plan.currentOutstanding.toPlainString())
                    put("monthlyAmount", plan.monthlyAmount.toPlainString())
                    put("interestRatePerMonth", plan.interestRatePerMonth.toPlainString())
                    put("interestRatePerAnnum", plan.interestRatePerAnnum.toPlainString())
                    put("totalInstallments", plan.totalInstallments)
                    put("paidInstallments", plan.paidInstallments)
                    put("startedDate", plan.startedDate)
                    put("nextDueDate", plan.nextDueDate)
                    put("notes", plan.notes)
                    put("scheduleDocumentId", plan.scheduleDocumentId)
                    put("scheduleDocumentName", plan.scheduleDocumentName)
                    if (plan.scheduleInstallments.isNotEmpty()) {
                        put("scheduleInstallments", encodeScheduleInstallments(plan.scheduleInstallments))
                    }
                },
            )
        }
        return array.toString()
    }

    private fun decodePlans(raw: String?): List<EmiPlan> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val monthlyAmount = obj.optString("monthlyAmount").toBigDecimalOrNull()
                        ?.takeIf { it > BigDecimal.ZERO } ?: continue
                    val total = obj.optInt("totalInstallments", 0).coerceAtLeast(1)
                    val paid = obj.optInt("paidInstallments", 0).coerceIn(0, total)
                    add(
                        EmiPlan(
                            id = id,
                            name = name,
                            emiType = obj.optString("emiType"),
                            lender = obj.optString("lender"),
                            totalLoanAmount = obj.optString("totalLoanAmount")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            currentOutstanding = obj.optString("currentOutstanding")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            monthlyAmount = monthlyAmount,
                            interestRatePerMonth = obj.optString("interestRatePerMonth")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            interestRatePerAnnum = obj.optString("interestRatePerAnnum")
                                .toBigDecimalOrNull() ?: BigDecimal.ZERO,
                            totalInstallments = total,
                            paidInstallments = paid,
                            startedDate = obj.optString("startedDate")
                                .ifBlank {
                                    EmiScheduleCalculations.firstDateFromMonthYear(
                                        obj.optString("startedMonthYear"),
                                    )
                                },
                            nextDueDate = obj.optString("nextDueDate"),
                            notes = obj.optString("notes"),
                            scheduleInstallments = decodeScheduleInstallments(
                                obj.optJSONArray("scheduleInstallments"),
                            ),
                            scheduleDocumentId = obj.optString("scheduleDocumentId"),
                            scheduleDocumentName = obj.optString("scheduleDocumentName"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    internal companion object {
        const val BASE_KEY_NAME = "emi_plans_json"
        val LEGACY_PLANS_JSON_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("emi_legacy_owner")

        fun encodeScheduleInstallments(
            installments: List<EmiScheduleInstallment>,
        ): JSONArray = JSONArray().apply {
            installments.forEach { row ->
                put(
                    JSONObject().apply {
                        put("number", row.number)
                        put("dueDate", row.dueDate)
                        row.payment?.let { put("payment", it.toPlainString()) }
                        row.principal?.let { put("principal", it.toPlainString()) }
                        row.interest?.let { put("interest", it.toPlainString()) }
                        row.remainingBalance?.let { put("remainingBalance", it.toPlainString()) }
                        row.isPaid?.let { put("isPaid", it) }
                    },
                )
            }
        }

        fun decodeScheduleInstallments(
            array: JSONArray?,
        ): List<EmiScheduleInstallment> {
            if (array == null) return emptyList()
            return buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val number = obj.optInt("number", 0)
                    if (number <= 0) continue
                    val dueDate = obj.optString("dueDate")
                    add(
                        EmiScheduleInstallment(
                            number = number,
                            dueDate = dueDate,
                            payment = obj.optString("payment").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            principal = obj.optString("principal").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            interest = obj.optString("interest").takeIf { it.isNotBlank() }?.toBigDecimalOrNull(),
                            remainingBalance = obj.optString("remainingBalance")
                                .takeIf { it.isNotBlank() }
                                ?.toBigDecimalOrNull(),
                            isPaid = if (obj.has("isPaid") && !obj.isNull("isPaid")) {
                                obj.optBoolean("isPaid")
                            } else {
                                null
                            },
                        ),
                    )
                }
            }.sortedBy { it.number }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LocalNotificationMessageDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : NotificationMessageRepository {

    private val dataStore = context.notificationMessagesDataStore

    override val messages: Flow<List<NotificationMessage>> = authRepository.currentAccount.flatMapLatest { account ->
        if (account == null) {
            flowOf(emptyList())
        } else {
            val key = scopedKeyFor(account.id)
            dataStore.data.map { preferences ->
                val raw = readScopedOrLegacyRaw(preferences, key, account.id)
                decodeMessages(raw)
                    .sortedByDescending(NotificationMessage::timestampMillis)
            }
        }
    }

    override suspend fun addMessage(message: NotificationMessage) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            val updated = (listOf(message) + current.filterNot { it.id == message.id })
                .sortedByDescending(NotificationMessage::timestampMillis)
                .take(MAX_STORED_MESSAGES)
            preferences[key] = encodeMessages(updated)
            claimLegacyOwner(preferences, accountId)
        }
    }

    override suspend fun addMessagesIfAbsent(
        messages: List<NotificationMessage>,
    ): List<NotificationMessage> {
        if (messages.isEmpty()) return emptyList()
        val accountId = activeAccountIdOrNull() ?: return emptyList()
        val key = scopedKeyFor(accountId)
        var inserted: List<NotificationMessage> = emptyList()
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            val existingIds = current.mapTo(mutableSetOf()) { it.id }
            val newItems = messages.filter { it.id !in existingIds }
            if (newItems.isEmpty()) {
                inserted = emptyList()
                return@edit
            }
            inserted = newItems
            val updated = (newItems + current)
                .sortedByDescending(NotificationMessage::timestampMillis)
                .take(MAX_STORED_MESSAGES)
            preferences[key] = encodeMessages(updated)
            claimLegacyOwner(preferences, accountId)
        }
        return inserted
    }

    override suspend fun markAsRead(id: String) {
        updateMessages { current ->
            current.map { if (it.id == id) it.copy(isRead = true) else it }
        }
    }

    override suspend fun markAllAsRead(category: NotificationCategory?) {
        updateMessages { current ->
            current.map { message ->
                if (category == null || message.category == category) {
                    message.copy(isRead = true)
                } else {
                    message
                }
            }
        }
    }

    override suspend fun moveToCategory(id: String, category: NotificationCategory) {
        updateMessages { current ->
            current.map { message ->
                if (message.id == id) {
                    message.copy(category = category, isRead = true)
                } else {
                    message
                }
            }
        }
    }

    override suspend fun deleteMessage(id: String) {
        updateMessages { current -> current.filterNot { it.id == id } }
    }

    override suspend fun clearCategory(category: NotificationCategory) {
        updateMessages { current -> current.filterNot { it.category == category } }
    }

    private suspend fun updateMessages(
        transform: (List<NotificationMessage>) -> List<NotificationMessage>,
    ) {
        val accountId = activeAccountIdOrNull() ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { preferences ->
            val current = decodeMessages(readScopedOrLegacyRaw(preferences, key, accountId))
            preferences[key] = encodeMessages(transform(current))
            claimLegacyOwner(preferences, accountId)
        }
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private fun readScopedOrLegacyRaw(
        preferences: Preferences,
        scopedKey: Preferences.Key<String>,
        accountId: String,
    ): String? {
        val scopedRaw = preferences[scopedKey]
        if (scopedRaw != null) return scopedRaw
        val allowLegacy = AccountScopeKey.shouldReadLegacyValue(
            legacyOwner = preferences[LEGACY_OWNER_KEY],
            accountId = accountId,
        )
        return if (allowLegacy) preferences[LEGACY_MESSAGES_KEY] else null
    }

    private fun claimLegacyOwner(
        preferences: MutablePreferences,
        accountId: String,
    ) {
        if (preferences[LEGACY_OWNER_KEY] == null) {
            preferences[LEGACY_OWNER_KEY] = accountId
        }
        if (AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)) {
            preferences.remove(LEGACY_MESSAGES_KEY)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    private fun decodeMessages(raw: String?): List<NotificationMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val category = NotificationCategory.fromStored(obj.optString("category"))
                        ?: NotificationCategory.INBOX
                    add(
                        NotificationMessage(
                            id = id,
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            category = category,
                            timestampMillis = obj.optLong("timestampMillis"),
                            isRead = obj.optBoolean("isRead", false),
                        )
                    )
                }
            }
        } catch (exception: JSONException) {
            AppLog.e(TAG, "decodeMessages :: Corrupt notification payload", exception)
            emptyList()
        }
    }

    private fun encodeMessages(messages: List<NotificationMessage>): String {
        val array = JSONArray()
        messages.forEach { message ->
            array.put(
                JSONObject().apply {
                    put("id", message.id)
                    put("title", message.title)
                    put("body", message.body)
                    put("category", message.category.name)
                    put("timestampMillis", message.timestampMillis)
                    put("isRead", message.isRead)
                }
            )
        }
        return array.toString()
    }

    companion object {
        private const val TAG = "NOTIFICATION STORE"
        private const val MAX_STORED_MESSAGES = 200
        private const val BASE_KEY_NAME = "messages_json"
        private val LEGACY_MESSAGES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("messages_legacy_owner")
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class SavingsGoalDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : SavingsGoalRepository {
    private val dataStore = context.settingsDataStore

    override val goals: Flow<List<SavingsGoal>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeGoals(prefs[key]) }
            }
        }

    override suspend fun saveGoal(goal: SavingsGoal) {
        updateGoals { current ->
            val index = current.indexOfFirst { it.id == goal.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, goal) }
            } else {
                current + goal
            }
        }
    }

    override suspend fun contribute(goalId: String, amount: BigDecimal) {
        if (amount <= BigDecimal.ZERO) return
        updateGoals { current ->
            current.map { goal ->
                if (goal.id == goalId) {
                    goal.copy(savedAmount = goal.savedAmount + amount)
                } else {
                    goal
                }
            }
        }
    }

    override suspend fun deleteGoal(goalId: String) {
        updateGoals { current -> current.filterNot { it.id == goalId } }
    }

    private suspend fun updateGoals(transform: (List<SavingsGoal>) -> List<SavingsGoal>) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = transform(decodeGoals(prefs[key]))
            prefs[key] = encodeGoals(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "SAVINGS GOALS"
        private const val BASE_KEY_NAME = "savings_goals_json"

        fun encodeGoals(goals: List<SavingsGoal>): String {
            val array = JSONArray()
            goals.forEach { goal ->
                array.put(
                    JSONObject().apply {
                        put("id", goal.id)
                        put("name", goal.name)
                        put("targetAmount", goal.targetAmount.toPlainString())
                        put("savedAmount", goal.savedAmount.toPlainString())
                        if (goal.targetDate.isNotBlank()) put("targetDate", goal.targetDate)
                    },
                )
            }
            return array.toString()
        }

        fun decodeGoals(raw: String?): List<SavingsGoal> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val obj = array.optJSONObject(index) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val target = obj.optString("targetAmount").toBigDecimalOrNull() ?: continue
                        val saved = obj.optString("savedAmount").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        add(
                            SavingsGoal(
                                id = id,
                                name = name,
                                targetAmount = target,
                                savedAmount = saved,
                                targetDate = obj.optString("targetDate"),
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeGoals :: Failed parsing savings goals", exception)
                emptyList()
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WalletDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : WalletRepository {
    private val dataStore = context.settingsDataStore

    override val wallets: Flow<List<Wallet>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyList())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeWallets(prefs[key]) }
            }
        }

    override suspend fun saveWallet(wallet: Wallet) {
        updateWallets { current ->
            val index = current.indexOfFirst { it.id == wallet.id }
            if (index >= 0) {
                current.toMutableList().apply { set(index, wallet) }
            } else {
                current + wallet
            }
        }
    }

    override suspend fun deleteWallet(walletId: String) {
        updateWallets { current -> current.filterNot { it.id == walletId } }
    }

    private suspend fun updateWallets(transform: (List<Wallet>) -> List<Wallet>) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = transform(decodeWallets(prefs[key]))
            prefs[key] = encodeWallets(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "WALLETS"
        private const val BASE_KEY_NAME = "wallets_json"

        fun encodeWallets(wallets: List<Wallet>): String {
            val array = JSONArray()
            wallets.forEach { wallet ->
                array.put(
                    JSONObject().apply {
                        put("id", wallet.id)
                        put("name", wallet.name)
                        put("type", wallet.type.name)
                        put("openingBalance", wallet.openingBalance.toPlainString())
                        wallet.creditLimit?.let { put("creditLimit", it.toPlainString()) }
                        wallet.billingDay?.let { put("billingDay", it) }
                    },
                )
            }
            return array.toString()
        }

        fun decodeWallets(raw: String?): List<Wallet> {
            if (raw.isNullOrBlank()) return emptyList()
            return try {
                val array = JSONArray(raw)
                buildList {
                    for (index in 0 until array.length()) {
                        val obj = array.optJSONObject(index) ?: continue
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        val type = WalletType.fromStored(obj.optString("type"))
                        val opening = obj.optString("openingBalance").toBigDecimalOrNull() ?: BigDecimal.ZERO
                        val creditLimit = obj.optString("creditLimit").toBigDecimalOrNull()
                        val billingDay = if (obj.has("billingDay")) obj.optInt("billingDay") else null
                        add(
                            Wallet(
                                id = id,
                                name = name,
                                type = type,
                                openingBalance = opening,
                                creditLimit = creditLimit,
                                billingDay = billingDay,
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeWallets :: Failed parsing wallets", exception)
                emptyList()
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class TrackedBillsDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : TrackedBillsRepository {
    private val dataStore = context.settingsDataStore

    override val states: Flow<Map<String, TrackedBillState>> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(emptyMap())
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs -> decodeStates(prefs[key]) }
            }
        }

    override suspend fun setStatus(merchantKey: String, status: TrackedBillStatus, date: String) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val normalizedKey = merchantKey.trim().lowercase()
        if (normalizedKey.isEmpty()) return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            val updated = decodeStates(prefs[key]).toMutableMap()
            if (status == TrackedBillStatus.ACTIVE) {
                updated.remove(normalizedKey)
            } else {
                updated[normalizedKey] = TrackedBillState(
                    merchantKey = normalizedKey,
                    status = status,
                    lastUpdatedDate = date,
                )
            }
            prefs[key] = encodeStates(updated)
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "TRACKED BILLS"
        private const val BASE_KEY_NAME = "tracked_bills_json"

        fun encodeStates(states: Map<String, TrackedBillState>): String {
            val root = JSONObject()
            states.forEach { [merchantKey, billState] ->
                root.put(
                    merchantKey,
                    JSONObject().apply {
                        put("status", billState.status.name)
                        put("lastUpdatedDate", billState.lastUpdatedDate)
                    },
                )
            }
            return root.toString()
        }

        fun decodeStates(raw: String?): Map<String, TrackedBillState> {
            if (raw.isNullOrBlank()) return emptyMap()
            return try {
                val root = JSONObject(raw)
                buildMap {
                    val keys = root.keys()
                    while (keys.hasNext()) {
                        val merchantKey = keys.next()
                        val obj = root.optJSONObject(merchantKey) ?: continue
                        put(
                            merchantKey,
                            TrackedBillState(
                                merchantKey = merchantKey,
                                status = TrackedBillStatus.fromStored(obj.optString("status")),
                                lastUpdatedDate = obj.optString("lastUpdatedDate"),
                            ),
                        )
                    }
                }
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodeStates :: Failed parsing tracked bills", exception)
                emptyMap()
            }
        }
    }
}

// --- FinVaultDatabase ---

@Database(
    entities = [
        TransactionEntity::class,
        TransactionSessionEntity::class,
        EmiPlanEntity::class,
        EmiInstallmentEntity::class,
        WalletEntity::class,
        SavingsGoalEntity::class,
        TrackedBillStateEntity::class,
        NotificationMessageEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@ColumnTypeConverters(RoomConverters::class)
abstract class FinVaultDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun emiDao(): EmiDao
    abstract fun walletDao(): WalletDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun trackedBillDao(): TrackedBillDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        const val DATABASE_NAME = "finvault.db"
    }
}

// --- FinVaultEntities ---

@Entity(
    tableName = "transactions",
    primaryKeys = ["account_id", "id"],
    indices = [
        Index(value = ["account_id", "date"]),
        Index(value = ["account_id", "wallet_id"]),
        Index(value = ["account_id", "type", "date"]),
    ],
)
data class TransactionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val date: String,
    val description: String,
    val amount: BigDecimal,
    val type: String,
    val notes: String = "",
    val tags: List<String> = emptyList(),
    @ColumnInfo(name = "payment_method") val paymentMethod: String? = null,
    @ColumnInfo(name = "category_override") val categoryOverride: String? = null,
    @ColumnInfo(name = "wallet_id") val walletId: String? = null,
) {
    fun toDomain(): ImportedTransaction = ImportedTransaction(
        id = id,
        date = date,
        description = description,
        amount = amount,
        type = runCatching { ImportedTransactionType.valueOf(type) }
            .getOrDefault(ImportedTransactionType.DEBIT),
        notes = notes,
        tags = tags,
        paymentMethod = paymentMethod?.takeIf { it.isNotBlank() },
        categoryOverride = categoryOverride?.takeIf { it.isNotBlank() },
        walletId = walletId?.takeIf { it.isNotBlank() },
    )

    companion object {
        fun fromDomain(accountId: String, tx: ImportedTransaction): TransactionEntity =
            TransactionEntity(
                accountId = accountId,
                id = tx.id,
                date = tx.date,
                description = tx.description,
                amount = tx.amount,
                type = tx.type.name,
                notes = tx.notes,
                tags = tx.tags,
                paymentMethod = tx.paymentMethod?.takeIf { it.isNotBlank() },
                categoryOverride = tx.categoryOverride?.takeIf { it.isNotBlank() },
                walletId = tx.walletId?.takeIf { it.isNotBlank() },
            )
    }
}

@Entity(
    tableName = "transaction_sessions",
    primaryKeys = ["account_id"],
)
data class TransactionSessionEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "source_name") val sourceName: String?,
    @ColumnInfo(name = "updated_at_millis") val updatedAtMillis: Long,
)

@Entity(
    tableName = "emi_plans",
    primaryKeys = ["account_id", "id"],
)
data class EmiPlanEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    val lender: String,
    @ColumnInfo(name = "monthly_amount") val monthlyAmount: BigDecimal,
    @ColumnInfo(name = "total_installments") val totalInstallments: Int,
    @ColumnInfo(name = "paid_installments") val paidInstallments: Int,
    @ColumnInfo(name = "next_due_date") val nextDueDate: String,
    val notes: String,
    @ColumnInfo(name = "emi_type") val emiType: String = "",
    @ColumnInfo(name = "total_loan_amount") val totalLoanAmount: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "current_outstanding") val currentOutstanding: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "interest_rate_per_month") val interestRatePerMonth: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "interest_rate_per_annum") val interestRatePerAnnum: BigDecimal = BigDecimal.ZERO,
    @ColumnInfo(name = "started_date") val startedDate: String = "",
    @ColumnInfo(name = "schedule_document_id") val scheduleDocumentId: String = "",
    @ColumnInfo(name = "schedule_document_name") val scheduleDocumentName: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(installments: List<EmiScheduleInstallment>): EmiPlan = EmiPlan(
        id = id,
        name = name,
        lender = lender,
        monthlyAmount = monthlyAmount,
        totalInstallments = totalInstallments,
        paidInstallments = paidInstallments,
        nextDueDate = nextDueDate,
        notes = notes,
        emiType = emiType,
        totalLoanAmount = totalLoanAmount,
        currentOutstanding = currentOutstanding,
        interestRatePerMonth = interestRatePerMonth,
        interestRatePerAnnum = interestRatePerAnnum,
        startedDate = startedDate,
        scheduleInstallments = installments,
        scheduleDocumentId = scheduleDocumentId,
        scheduleDocumentName = scheduleDocumentName,
    )

    companion object {
        fun fromDomain(accountId: String, plan: EmiPlan, sortOrder: Int): EmiPlanEntity =
            EmiPlanEntity(
                accountId = accountId,
                id = plan.id,
                name = plan.name,
                lender = plan.lender,
                monthlyAmount = plan.monthlyAmount,
                totalInstallments = plan.totalInstallments,
                paidInstallments = plan.paidInstallments,
                nextDueDate = plan.nextDueDate,
                notes = plan.notes,
                emiType = plan.emiType,
                totalLoanAmount = plan.totalLoanAmount,
                currentOutstanding = plan.currentOutstanding,
                interestRatePerMonth = plan.interestRatePerMonth,
                interestRatePerAnnum = plan.interestRatePerAnnum,
                startedDate = plan.startedDate,
                scheduleDocumentId = plan.scheduleDocumentId,
                scheduleDocumentName = plan.scheduleDocumentName,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "emi_installments",
    primaryKeys = ["account_id", "emi_plan_id", "number"],
    foreignKeys = [
        ForeignKey(
            entity = EmiPlanEntity::class,
            parentColumns = ["account_id", "id"],
            childColumns = ["account_id", "emi_plan_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["account_id", "emi_plan_id"]),
    ],
)
data class EmiInstallmentEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "emi_plan_id") val emiPlanId: String,
    val number: Int,
    @ColumnInfo(name = "due_date") val dueDate: String,
    val payment: BigDecimal? = null,
    val principal: BigDecimal? = null,
    val interest: BigDecimal? = null,
    @ColumnInfo(name = "remaining_balance") val remainingBalance: BigDecimal? = null,
    @ColumnInfo(name = "is_paid") val isPaid: Boolean? = null,
) {
    fun toDomain(): EmiScheduleInstallment = EmiScheduleInstallment(
        number = number,
        dueDate = dueDate,
        payment = payment,
        principal = principal,
        interest = interest,
        remainingBalance = remainingBalance,
        isPaid = isPaid,
    )

    companion object {
        fun fromDomain(
            accountId: String,
            emiPlanId: String,
            row: EmiScheduleInstallment,
        ): EmiInstallmentEntity = EmiInstallmentEntity(
            accountId = accountId,
            emiPlanId = emiPlanId,
            number = row.number,
            dueDate = row.dueDate,
            payment = row.payment,
            principal = row.principal,
            interest = row.interest,
            remainingBalance = row.remainingBalance,
            isPaid = row.isPaid,
        )
    }
}

@Entity(
    tableName = "wallets",
    primaryKeys = ["account_id", "id"],
)
data class WalletEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    val type: String,
    @ColumnInfo(name = "opening_balance") val openingBalance: BigDecimal,
    @ColumnInfo(name = "credit_limit") val creditLimit: BigDecimal? = null,
    @ColumnInfo(name = "billing_day") val billingDay: Int? = null,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(): Wallet = Wallet(
        id = id,
        name = name,
        type = WalletType.fromStored(type),
        openingBalance = openingBalance,
        creditLimit = creditLimit,
        billingDay = billingDay,
    )

    companion object {
        fun fromDomain(accountId: String, wallet: Wallet, sortOrder: Int): WalletEntity =
            WalletEntity(
                accountId = accountId,
                id = wallet.id,
                name = wallet.name,
                type = wallet.type.name,
                openingBalance = wallet.openingBalance,
                creditLimit = wallet.creditLimit,
                billingDay = wallet.billingDay,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "savings_goals",
    primaryKeys = ["account_id", "id"],
)
data class SavingsGoalEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val name: String,
    @ColumnInfo(name = "target_amount") val targetAmount: BigDecimal,
    @ColumnInfo(name = "saved_amount") val savedAmount: BigDecimal,
    @ColumnInfo(name = "target_date") val targetDate: String = "",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
) {
    fun toDomain(): SavingsGoal = SavingsGoal(
        id = id,
        name = name,
        targetAmount = targetAmount,
        savedAmount = savedAmount,
        targetDate = targetDate,
    )

    companion object {
        fun fromDomain(accountId: String, goal: SavingsGoal, sortOrder: Int): SavingsGoalEntity =
            SavingsGoalEntity(
                accountId = accountId,
                id = goal.id,
                name = goal.name,
                targetAmount = goal.targetAmount,
                savedAmount = goal.savedAmount,
                targetDate = goal.targetDate,
                sortOrder = sortOrder,
            )
    }
}

@Entity(
    tableName = "tracked_bill_states",
    primaryKeys = ["account_id", "merchant_key"],
)
data class TrackedBillStateEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "merchant_key") val merchantKey: String,
    val status: String,
    @ColumnInfo(name = "last_updated_date") val lastUpdatedDate: String = "",
) {
    fun toDomain(): TrackedBillState = TrackedBillState(
        merchantKey = merchantKey,
        status = TrackedBillStatus.fromStored(status),
        lastUpdatedDate = lastUpdatedDate,
    )

    companion object {
        fun fromDomain(accountId: String, state: TrackedBillState): TrackedBillStateEntity =
            TrackedBillStateEntity(
                accountId = accountId,
                merchantKey = state.merchantKey,
                status = state.status.name,
                lastUpdatedDate = state.lastUpdatedDate,
            )
    }
}

@Entity(
    tableName = "notifications",
    primaryKeys = ["account_id", "id"],
    indices = [
        Index(value = ["account_id", "category", "timestamp_millis"]),
    ],
)
data class NotificationMessageEntity(
    @ColumnInfo(name = "account_id") val accountId: String,
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    @ColumnInfo(name = "timestamp_millis") val timestampMillis: Long,
    @ColumnInfo(name = "is_read") val isRead: Boolean = false,
) {
    fun toDomain(): NotificationMessage = NotificationMessage(
        id = id,
        title = title,
        body = body,
        category = NotificationCategory.fromStored(category) ?: NotificationCategory.INBOX,
        timestampMillis = timestampMillis,
        isRead = isRead,
    )

    companion object {
        fun fromDomain(accountId: String, message: NotificationMessage): NotificationMessageEntity =
            NotificationMessageEntity(
                accountId = accountId,
                id = message.id,
                title = message.title,
                body = message.body,
                category = message.category.name,
                timestampMillis = message.timestampMillis,
                isRead = message.isRead,
            )
    }
}

// --- FinVaultDaos ---

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE account_id = :accountId ORDER BY date DESC, rowid ASC")
    fun observeTransactions(accountId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE account_id = :accountId ORDER BY date DESC, rowid ASC")
    suspend fun getTransactions(accountId: String): List<TransactionEntity>

    @Query("SELECT * FROM transaction_sessions WHERE account_id = :accountId LIMIT 1")
    fun observeSession(accountId: String): Flow<TransactionSessionEntity?>

    @Query("SELECT * FROM transaction_sessions WHERE account_id = :accountId LIMIT 1")
    suspend fun getSession(accountId: String): TransactionSessionEntity?

    @Query("SELECT COUNT(*) FROM transactions WHERE account_id = :accountId")
    suspend fun countTransactions(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(item: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: TransactionSessionEntity)

    @Query("DELETE FROM transactions WHERE account_id = :accountId AND id IN (:ids)")
    suspend fun deleteTransactionsByIds(accountId: String, ids: List<String>)

    @Query("DELETE FROM transactions WHERE account_id = :accountId")
    suspend fun deleteAllForAccount(accountId: String)

    @Query("DELETE FROM transaction_sessions WHERE account_id = :accountId")
    suspend fun deleteSessionForAccount(accountId: String)

    @Query(
        """
        UPDATE transactions
        SET category_override = :category
        WHERE account_id = :accountId AND id IN (:ids)
        """,
    )
    suspend fun updateCategoryForIds(accountId: String, ids: List<String>, category: String?)

    @Transaction
    suspend fun replaceSession(
        accountId: String,
        transactions: List<TransactionEntity>,
        sourceName: String?,
        updatedAtMillis: Long,
    ) {
        deleteAllForAccount(accountId)
        if (transactions.isEmpty()) {
            deleteSessionForAccount(accountId)
        } else {
            upsertTransactions(transactions)
            upsertSession(
                TransactionSessionEntity(
                    accountId = accountId,
                    sourceName = sourceName,
                    updatedAtMillis = updatedAtMillis,
                ),
            )
        }
    }
}

@Dao
interface EmiDao {
    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observePlans(accountId: String): Flow<List<EmiPlanEntity>>

    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getPlans(accountId: String): List<EmiPlanEntity>

    @Query(
        """
        SELECT * FROM emi_installments
        WHERE account_id = :accountId
        ORDER BY emi_plan_id ASC, number ASC
        """,
    )
    fun observeInstallments(accountId: String): Flow<List<EmiInstallmentEntity>>

    @Query(
        """
        SELECT * FROM emi_installments
        WHERE account_id = :accountId AND emi_plan_id = :planId
        ORDER BY number ASC
        """,
    )
    suspend fun getInstallmentsForPlan(accountId: String, planId: String): List<EmiInstallmentEntity>

    @Query("SELECT COUNT(*) FROM emi_plans WHERE account_id = :accountId")
    suspend fun countPlans(accountId: String): Int

    @Query("SELECT COALESCE(MIN(sort_order), 0) FROM emi_plans WHERE account_id = :accountId")
    suspend fun minSortOrder(accountId: String): Int

    @Query("SELECT * FROM emi_plans WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getPlanById(accountId: String, id: String): EmiPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: EmiPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlans(plans: List<EmiPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInstallments(installments: List<EmiInstallmentEntity>)

    @Query("DELETE FROM emi_plans WHERE account_id = :accountId AND id = :id")
    suspend fun deletePlan(accountId: String, id: String)

    @Query("DELETE FROM emi_installments WHERE account_id = :accountId AND emi_plan_id = :planId")
    suspend fun deleteInstallmentsForPlan(accountId: String, planId: String)

    @Query("DELETE FROM emi_plans WHERE account_id = :accountId")
    suspend fun deleteAllPlansForAccount(accountId: String)

    @Transaction
    suspend fun savePlanWithInstallments(
        plan: EmiPlanEntity,
        installments: List<EmiInstallmentEntity>,
    ) {
        upsertPlan(plan)
        deleteInstallmentsForPlan(plan.accountId, plan.id)
        if (installments.isNotEmpty()) {
            upsertInstallments(installments)
        }
    }

    @Transaction
    suspend fun replaceAllForAccount(
        accountId: String,
        plans: List<EmiPlanEntity>,
        installments: List<EmiInstallmentEntity>,
    ) {
        deleteAllPlansForAccount(accountId)
        if (plans.isNotEmpty()) {
            upsertPlans(plans)
        }
        if (installments.isNotEmpty()) {
            upsertInstallments(installments)
        }
    }
}

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observeWallets(accountId: String): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getWallets(accountId: String): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getWalletById(accountId: String, id: String): WalletEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM wallets WHERE account_id = :accountId")
    suspend fun nextSortOrder(accountId: String): Int

    @Query("SELECT COUNT(*) FROM wallets WHERE account_id = :accountId")
    suspend fun countWallets(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallet(wallet: WalletEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWallets(wallets: List<WalletEntity>)

    @Query("DELETE FROM wallets WHERE account_id = :accountId AND id = :id")
    suspend fun deleteWallet(accountId: String, id: String)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    fun observeGoals(accountId: String): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId ORDER BY sort_order ASC, rowid ASC")
    suspend fun getGoals(accountId: String): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE account_id = :accountId AND id = :id LIMIT 1")
    suspend fun getGoalById(accountId: String, id: String): SavingsGoalEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM savings_goals WHERE account_id = :accountId")
    suspend fun nextSortOrder(accountId: String): Int

    @Query("SELECT COUNT(*) FROM savings_goals WHERE account_id = :accountId")
    suspend fun countGoals(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<SavingsGoalEntity>)

    @Query("DELETE FROM savings_goals WHERE account_id = :accountId AND id = :id")
    suspend fun deleteGoal(accountId: String, id: String)
}

@Dao
interface TrackedBillDao {
    @Query("SELECT * FROM tracked_bill_states WHERE account_id = :accountId")
    fun observeStates(accountId: String): Flow<List<TrackedBillStateEntity>>

    @Query("SELECT * FROM tracked_bill_states WHERE account_id = :accountId")
    suspend fun getStates(accountId: String): List<TrackedBillStateEntity>

    @Query("SELECT COUNT(*) FROM tracked_bill_states WHERE account_id = :accountId")
    suspend fun countStates(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: TrackedBillStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStates(states: List<TrackedBillStateEntity>)

    @Query("DELETE FROM tracked_bill_states WHERE account_id = :accountId AND merchant_key = :merchantKey")
    suspend fun deleteState(accountId: String, merchantKey: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE account_id = :accountId ORDER BY timestamp_millis DESC")
    fun observeMessages(accountId: String): Flow<List<NotificationMessageEntity>>

    @Query("SELECT * FROM notifications WHERE account_id = :accountId ORDER BY timestamp_millis DESC")
    suspend fun getMessages(accountId: String): List<NotificationMessageEntity>

    @Query("SELECT id FROM notifications WHERE account_id = :accountId AND id IN (:ids)")
    suspend fun getExistingIds(accountId: String, ids: List<String>): List<String>

    @Query("SELECT COUNT(*) FROM notifications WHERE account_id = :accountId")
    suspend fun countMessages(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: NotificationMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<NotificationMessageEntity>)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId AND id = :id")
    suspend fun markAsRead(accountId: String, id: String)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId")
    suspend fun markAllAsRead(accountId: String)

    @Query("UPDATE notifications SET is_read = 1 WHERE account_id = :accountId AND category = :category")
    suspend fun markCategoryAsRead(accountId: String, category: String)

    @Query(
        """
        UPDATE notifications
        SET category = :category, is_read = 1
        WHERE account_id = :accountId AND id = :id
        """,
    )
    suspend fun moveToCategory(accountId: String, id: String, category: String)

    @Query("DELETE FROM notifications WHERE account_id = :accountId AND id = :id")
    suspend fun deleteMessage(accountId: String, id: String)

    @Query("DELETE FROM notifications WHERE account_id = :accountId AND category = :category")
    suspend fun clearCategory(accountId: String, category: String)

    @Query(
        """
        DELETE FROM notifications
        WHERE account_id = :accountId
          AND id NOT IN (
              SELECT id FROM notifications
              WHERE account_id = :accountId
              ORDER BY timestamp_millis DESC
              LIMIT :maxCount
          )
        """,
    )
    suspend fun trimOverflow(accountId: String, maxCount: Int)
}

// --- RoomConverters ---

class RoomConverters {
    @ColumnTypeConverter
    fun fromBigDecimal(value: BigDecimal?): String? = value?.toPlainString()

    @ColumnTypeConverter
    fun toBigDecimal(value: String?): BigDecimal? = value?.takeIf { it.isNotBlank() }?.toBigDecimalOrNull()

    @ColumnTypeConverter
    fun fromStringList(values: List<String>?): String {
        if (values.isNullOrEmpty()) return ""
        return values.joinToString(separator = TAG_DELIMITER.toString()) { item ->
            item.replace(ESCAPE_CHAR.toString(), "$ESCAPE_CHAR$ESCAPE_CHAR")
                .replace(TAG_DELIMITER.toString(), "$ESCAPE_CHAR$ESCAPED_DELIMITER")
        }
    }

    @ColumnTypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        for (ch in raw) {
            when {
                escaping -> {
                    if (ch == ESCAPED_DELIMITER) {
                        current.append(TAG_DELIMITER)
                    } else {
                        current.append(ch)
                    }
                    escaping = false
                }
                ch == ESCAPE_CHAR -> escaping = true
                ch == TAG_DELIMITER -> {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current.clear()
                    }
                }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }

    private companion object {
        const val TAG_DELIMITER = '\u001F'
        const val ESCAPE_CHAR = '\\'
        const val ESCAPED_DELIMITER = 'u'
    }
}

// --- RoomLegacyMigrationFlags ---

@Singleton
class RoomLegacyMigrationFlags @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.settingsDataStore

    suspend fun isMigrated(domain: String, accountId: String): Boolean {
        val key = keyFor(domain, accountId)
        return dataStore.data.first()[key] == true
    }

    suspend fun markMigrated(domain: String, accountId: String) {
        val key = keyFor(domain, accountId)
        dataStore.edit { prefs -> prefs[key] = true }
    }

    private fun keyFor(domain: String, accountId: String) =
        booleanPreferencesKey(
            AccountScopeKey.scopedPreferenceKey("room_migrated_$domain", accountId),
        )

    companion object {
        const val DOMAIN_TRANSACTIONS = "transactions"
        const val DOMAIN_EMIS = "emis"
        const val DOMAIN_WALLETS = "wallets"
        const val DOMAIN_SAVINGS_GOALS = "savings_goals"
        const val DOMAIN_TRACKED_BILLS = "tracked_bills"
        const val DOMAIN_NOTIFICATIONS = "notifications"
    }
}

// --- LocalAuthDataStore ---

private val Context.authDataStore by preferencesDataStore(name = "auth_store")

@Singleton
class LocalAuthDataStore @Inject constructor(
    @ApplicationContext context: Context
) : AuthRepository {
    private val dataStore = context.authDataStore

    override val currentAccount: Flow<UserAccount?> = dataStore.data.map { preferences ->
        val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY] ?: return@map null
        val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
        records.firstOrNull { it.id == activeId }?.toDomain()
    }

    override suspend fun register(request: RegistrationRequest): UserAccount =
        withContext(Dispatchers.IO) {
            val firstName = request.firstName.trim()
            val lastName = request.lastName.trim()
            val email = request.email.trim().lowercase()
            val mobile = request.mobileNumber.trim()
            val username = request.username.trim().ifEmpty {
                email.substringBefore("@").takeIf { email.isNotEmpty() }.orEmpty()
            }
            val pin = request.pin.trim()
            val password = request.password
            val confirmPassword = request.confirmPassword

            if (firstName.isEmpty() || (email.isEmpty() && mobile.isEmpty() && username.isEmpty())) {
                throw AuthException(AuthError.MissingRequiredFields)
            }
            if (email.isNotEmpty() && !EMAIL_REGEX.matches(email)) {
                throw AuthException(AuthError.InvalidEmail)
            }
            if (password.length < MIN_PASSWORD_LENGTH) {
                throw AuthException(AuthError.PasswordTooShort)
            }
            if (password != confirmPassword) {
                throw AuthException(AuthError.PasswordsDoNotMatch)
            }
            if (pin.isNotEmpty() && !PIN_REGEX.matches(pin)) {
                throw AuthException(AuthError.InvalidPin)
            }

            val passwordHash = PasswordHasher.hash(password)
            val pinHash = pin.takeIf { it.isNotEmpty() }?.let(PasswordHasher::hash)

            var created: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
                val duplicate = records.any { existing ->
                    (email.isNotEmpty() && existing.email.equals(email, ignoreCase = true)) ||
                        (mobile.isNotEmpty() && CountryDialCodes.matchesMobileNumber(existing.mobileNumber, mobile)) ||
                        (username.isNotEmpty() && existing.username.equals(username, ignoreCase = true))
                }
                if (duplicate) {
                    throw AuthException(AuthError.AccountAlreadyExists)
                }

                val account = StoredAccount(
                    id = UUID.randomUUID().toString(),
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    mobileNumber = mobile,
                    username = username,
                    dateOfBirth = request.dateOfBirth.trim(),
                    gender = request.gender.trim(),
                    residentialAddress = request.residentialAddress.trim(),
                    permanentAddress = request.permanentAddress.trim(),
                    provider = AuthProvider.LOCAL,
                    passwordHash = passwordHash,
                    pinHash = pinHash
                )
                records.add(account)
                preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
                preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
                created = account
            }
            created?.toDomain() ?: throw AuthException(AuthError.MissingRequiredFields)
        }

    override suspend fun loginWithLocal(
        identityType: LocalLoginIdentityType,
        credentialType: LocalLoginCredentialType,
        identity: String,
        secret: String
    ): UserAccount = withContext(Dispatchers.IO) {
        if (credentialType == LocalLoginCredentialType.OTP) {
            throw AuthException(AuthError.OtpNotAvailableOffline)
        }
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty() || secret.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }

        var matchedAccount: StoredAccount? = null
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            val account = records.firstOrNull { record ->
                when (identityType) {
                    LocalLoginIdentityType.EMAIL ->
                        record.email.equals(normalizedIdentity, ignoreCase = true)
                    LocalLoginIdentityType.MOBILE ->
                        CountryDialCodes.matchesMobileNumber(record.mobileNumber, normalizedIdentity)
                    LocalLoginIdentityType.USERNAME ->
                        record.username.equals(normalizedIdentity, ignoreCase = true)
                }
            } ?: throw AuthException(AuthError.AccountNotFound)

            val verified = when (credentialType) {
                LocalLoginCredentialType.PASSWORD ->
                    PasswordHasher.verify(secret, account.passwordHash)
                LocalLoginCredentialType.PIN -> {
                    if (account.pinHash.isNullOrBlank()) {
                        throw AuthException(AuthError.PinNotSet)
                    }
                    PasswordHasher.verify(secret, account.pinHash)
                }
                LocalLoginCredentialType.OTP -> false
            }
            if (!verified) {
                throw AuthException(AuthError.InvalidCredentials)
            }

            preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
            preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
            matchedAccount = account
        }
        matchedAccount?.toDomain() ?: throw AuthException(AuthError.AccountNotFound)
    }

    override suspend fun loginWithGoogle(email: String, displayName: String?): UserAccount =
        withContext(Dispatchers.IO) {
            val normalizedEmail = email.trim().lowercase()
            if (normalizedEmail.isEmpty()) {
                throw AuthException(AuthError.GoogleSignInFailed)
            }

            var signedIn: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
                val existing = records.firstOrNull {
                    it.email.equals(normalizedEmail, ignoreCase = true)
                }
                val account = if (existing != null) {
                    existing
                } else {
                    val nameParts = displayName?.trim()?.split(Regex("\\s+")).orEmpty()
                    val first = nameParts.firstOrNull().orEmpty()
                        .ifEmpty { normalizedEmail.substringBefore("@") }
                    val last = nameParts.drop(1).joinToString(" ")
                    StoredAccount(
                        id = UUID.randomUUID().toString(),
                        firstName = first,
                        lastName = last,
                        email = normalizedEmail,
                        mobileNumber = "",
                        username = normalizedEmail.substringBefore("@"),
                        dateOfBirth = "",
                        gender = "",
                        residentialAddress = "",
                        permanentAddress = "",
                        provider = AuthProvider.GOOGLE,
                        passwordHash = null,
                        pinHash = null
                    ).also { records.add(it) }
                }
                preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
                preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
                signedIn = account
            }
            signedIn?.toDomain() ?: throw AuthException(AuthError.GoogleSignInFailed)
        }

    override suspend fun loginWithFacebook(
        facebookUserId: String,
        email: String?,
        displayName: String?
    ): UserAccount = withContext(Dispatchers.IO) {
        val normalizedId = facebookUserId.trim()
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        if (normalizedId.isEmpty() && normalizedEmail.isEmpty()) {
            throw AuthException(AuthError.FacebookSignInFailed)
        }
        val fallbackUsername = if (normalizedId.isNotEmpty()) {
            "fb_$normalizedId"
        } else {
            normalizedEmail.substringBefore("@")
        }

        var signedIn: StoredAccount? = null
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val existing = records.firstOrNull { record ->
                (normalizedEmail.isNotEmpty() && record.email.equals(normalizedEmail, ignoreCase = true)) ||
                    record.username.equals(fallbackUsername, ignoreCase = true)
            }
            val account = if (existing != null) {
                existing
            } else {
                val nameParts = displayName?.trim()?.split(Regex("\\s+")).orEmpty()
                val first = nameParts.firstOrNull().orEmpty()
                    .ifEmpty { normalizedEmail.substringBefore("@").ifEmpty { "Facebook" } }
                val last = nameParts.drop(1).joinToString(" ")
                StoredAccount(
                    id = UUID.randomUUID().toString(),
                    firstName = first,
                    lastName = last,
                    email = normalizedEmail,
                    mobileNumber = "",
                    username = fallbackUsername,
                    dateOfBirth = "",
                    gender = "",
                    residentialAddress = "",
                    permanentAddress = "",
                    provider = AuthProvider.FACEBOOK,
                    passwordHash = null,
                    pinHash = null
                ).also { records.add(it) }
            }
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
            preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
            signedIn = account
        }
        signedIn?.toDomain() ?: throw AuthException(AuthError.FacebookSignInFailed)
    }

    override suspend fun verifyCurrentAccountPassword(password: String): Boolean =
        withContext(Dispatchers.IO) {
            if (password.isEmpty()) return@withContext false
            val preferences = dataStore.data.first()
            val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY] ?: return@withContext false
            val account = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                .firstOrNull { it.id == activeId }
                ?: return@withContext false
            val storedHash = account.passwordHash ?: return@withContext false
            PasswordHasher.verify(password, storedHash)
        }

    override suspend fun hasLocalAccount(): Boolean =
        withContext(Dispatchers.IO) {
            val preferences = dataStore.data.first()
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            records.any { it.provider == AuthProvider.LOCAL }
        }

    override suspend fun loginWithBiometric(): UserAccount =
        withContext(Dispatchers.IO) {
            var matched: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                val lastId = preferences[LAST_LOCAL_ACCOUNT_ID_KEY]
                val account = records.firstOrNull { it.id == lastId && it.provider == AuthProvider.LOCAL }
                    ?: records.lastOrNull { it.provider == AuthProvider.LOCAL }
                    ?: throw AuthException(AuthError.AccountNotFound)
                preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
                preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
                matched = account
            }
            matched?.toDomain() ?: throw AuthException(AuthError.AccountNotFound)
        }

    override suspend fun resetPasswordWithPin(
        identityType: LocalLoginIdentityType,
        identity: String,
        pin: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty() || pin.trim().isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { record -> matchesIdentity(record, identityType, normalizedIdentity) }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            val account = records[index]
            if (account.pinHash.isNullOrBlank()) throw AuthException(AuthError.PinNotSet)
            if (!PasswordHasher.verify(pin.trim(), account.pinHash)) {
                throw AuthException(AuthError.InvalidCredentials)
            }
            records[index] = account.copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    override suspend fun resetPasswordWithBiometric(
        identityType: LocalLoginIdentityType,
        identity: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { record -> matchesIdentity(record, identityType, normalizedIdentity) }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            records[index] = records[index].copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    override suspend fun requestPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String
    ): PasswordResetChallenge = withContext(Dispatchers.IO) {
        val normalized = normalizeResetDestination(channel, destination)
        val otp = generateOtpCode()
        val otpHash = PasswordHasher.hash(otp)
        val expiresAt = System.currentTimeMillis() + RESET_CHALLENGE_TTL_MILLIS

        // Dev/offline mode resolves the local account directly; a production backend should
        // return a generic response to avoid revealing whether an account exists.
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            val identityType = when (channel) {
                PasswordResetChannel.EMAIL -> LocalLoginIdentityType.EMAIL
                PasswordResetChannel.SMS -> LocalLoginIdentityType.MOBILE
            }
            val account = records.firstOrNull { matchesIdentity(it, identityType, normalized) }
                ?: throw AuthException(AuthError.AccountNotFound)
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filterNot { it.accountId == account.id && it.kind == RESET_KIND_OTP }
                .toMutableList()
            challenges.add(
                StoredResetChallenge(
                    id = UUID.randomUUID().toString(),
                    accountId = account.id,
                    kind = RESET_KIND_OTP,
                    channel = channel,
                    destination = normalized,
                    secretHash = otpHash,
                    expiresAtMillis = expiresAt,
                    attempts = 0
                )
            )
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        PasswordResetChallenge(
            channel = channel,
            destination = normalized,
            expiresAtMillis = expiresAt,
            devPreviewCode = otp
        )
    }

    override suspend fun verifyPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String,
        otp: String
    ): String = withContext(Dispatchers.IO) {
        val normalized = normalizeResetDestination(channel, destination)
        val cleanedOtp = otp.trim()
        if (!OTP_REGEX.matches(cleanedOtp)) {
            throw AuthException(AuthError.InvalidOtp)
        }
        val now = System.currentTimeMillis()
        val resetToken = generateResetToken()
        val resetTokenHash = PasswordHasher.hash(resetToken)
        var failureToThrow: AuthError? = null

        dataStore.edit { preferences ->
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filter { it.expiresAtMillis > now }
                .toMutableList()
            val index = challenges.indexOfFirst {
                it.kind == RESET_KIND_OTP &&
                    it.channel == channel &&
                    destinationMatches(channel, it.destination, normalized)
            }
            if (index == -1) {
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                failureToThrow = AuthError.OtpExpired
                return@edit
            }
            val challenge = challenges[index]
            if (challenge.attempts >= MAX_OTP_ATTEMPTS) {
                challenges.removeAt(index)
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                failureToThrow = AuthError.OtpTooManyAttempts
                return@edit
            }
            if (!PasswordHasher.verify(cleanedOtp, challenge.secretHash)) {
                val updatedAttempts = challenge.attempts + 1
                if (updatedAttempts >= MAX_OTP_ATTEMPTS) {
                    challenges.removeAt(index)
                    failureToThrow = AuthError.OtpTooManyAttempts
                } else {
                    challenges[index] = challenge.copy(attempts = updatedAttempts)
                    failureToThrow = AuthError.InvalidOtp
                }
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                return@edit
            }
            // Replace the consumed OTP challenge with a single-use reset token challenge.
            challenges.removeAt(index)
            challenges.removeAll { it.accountId == challenge.accountId && it.kind == RESET_KIND_TOKEN }
            challenges.add(
                StoredResetChallenge(
                    id = UUID.randomUUID().toString(),
                    accountId = challenge.accountId,
                    kind = RESET_KIND_TOKEN,
                    channel = channel,
                    destination = challenge.destination,
                    secretHash = resetTokenHash,
                    expiresAtMillis = now + RESET_CHALLENGE_TTL_MILLIS,
                    attempts = 0
                )
            )
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        failureToThrow?.let { throw AuthException(it) }
        resetToken
    }

    override suspend fun requestPasswordResetLink(email: String): PasswordResetChallenge =
        withContext(Dispatchers.IO) {
            val normalizedEmail = normalizeResetDestination(PasswordResetChannel.EMAIL, email)
            val token = generateResetToken()
            val tokenHash = PasswordHasher.hash(token)
            val expiresAt = System.currentTimeMillis() + RESET_CHALLENGE_TTL_MILLIS

            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                val account = records.firstOrNull {
                    matchesIdentity(it, LocalLoginIdentityType.EMAIL, normalizedEmail)
                } ?: throw AuthException(AuthError.AccountNotFound)
                val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                    .filterNot { it.accountId == account.id && it.kind == RESET_KIND_TOKEN }
                    .toMutableList()
                challenges.add(
                    StoredResetChallenge(
                        id = UUID.randomUUID().toString(),
                        accountId = account.id,
                        kind = RESET_KIND_TOKEN,
                        channel = PasswordResetChannel.EMAIL,
                        destination = normalizedEmail,
                        secretHash = tokenHash,
                        expiresAtMillis = expiresAt,
                        attempts = 0
                    )
                )
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
            }
            PasswordResetChallenge(
                channel = PasswordResetChannel.EMAIL,
                destination = normalizedEmail,
                expiresAtMillis = expiresAt,
                devResetLink = "$RESET_DEEP_LINK_PREFIX$token"
            )
        }

    override suspend fun validatePasswordResetToken(token: String): Boolean =
        withContext(Dispatchers.IO) {
            val cleanedToken = token.trim()
            if (cleanedToken.isEmpty()) return@withContext false
            val now = System.currentTimeMillis()
            val preferences = dataStore.data.first()
            parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY]).any {
                it.kind == RESET_KIND_TOKEN &&
                    it.expiresAtMillis > now &&
                    PasswordHasher.verify(cleanedToken, it.secretHash)
            }
        }

    override suspend fun resetPasswordWithToken(
        token: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val cleanedToken = token.trim()
        if (cleanedToken.isEmpty()) {
            throw AuthException(AuthError.InvalidResetLink)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        val now = System.currentTimeMillis()

        dataStore.edit { preferences ->
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filter { it.expiresAtMillis > now }
                .toMutableList()
            val challengeIndex = challenges.indexOfFirst {
                it.kind == RESET_KIND_TOKEN && PasswordHasher.verify(cleanedToken, it.secretHash)
            }
            if (challengeIndex == -1) {
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                throw AuthException(AuthError.InvalidResetLink)
            }
            val challenge = challenges[challengeIndex]
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val accountIndex = records.indexOfFirst { it.id == challenge.accountId }
            if (accountIndex == -1) {
                challenges.removeAt(challengeIndex)
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                throw AuthException(AuthError.AccountNotFound)
            }
            records[accountIndex] = records[accountIndex].copy(passwordHash = newHash)
            challenges.removeAll { it.accountId == challenge.accountId }
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        Unit
    }

    private fun normalizeResetDestination(
        channel: PasswordResetChannel,
        destination: String
    ): String {
        val trimmed = destination.trim()
        if (trimmed.isEmpty()) throw AuthException(AuthError.MissingRequiredFields)
        return when (channel) {
            PasswordResetChannel.EMAIL -> {
                val lower = trimmed.lowercase()
                if (!EMAIL_REGEX.matches(lower)) throw AuthException(AuthError.InvalidEmail)
                lower
            }
            PasswordResetChannel.SMS -> trimmed
        }
    }

    private fun destinationMatches(
        channel: PasswordResetChannel,
        stored: String,
        candidate: String
    ): Boolean = when (channel) {
        PasswordResetChannel.EMAIL -> stored.equals(candidate, ignoreCase = true)
        PasswordResetChannel.SMS -> CountryDialCodes.matchesMobileNumber(stored, candidate)
    }

    private fun generateOtpCode(): String {
        val value = SECURE_RANDOM.nextInt(1_000_000)
        return value.toString().padStart(6, '0')
    }

    private fun generateResetToken(): String {
        val bytes = ByteArray(24)
        SECURE_RANDOM.nextBytes(bytes)
        return bytes.joinToString(separator = "") { "%02x".format(it) }
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        if (currentPassword.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY]
                ?: throw AuthException(AuthError.AccountNotFound)
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { it.id == activeId }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            val account = records[index]
            val storedHash = account.passwordHash ?: throw AuthException(AuthError.CurrentPasswordIncorrect)
            if (!PasswordHasher.verify(currentPassword, storedHash)) {
                throw AuthException(AuthError.CurrentPasswordIncorrect)
            }
            records[index] = account.copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    private fun validateNewPassword(newPassword: String, confirmPassword: String) {
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            throw AuthException(AuthError.PasswordTooShort)
        }
        if (newPassword != confirmPassword) {
            throw AuthException(AuthError.PasswordsDoNotMatch)
        }
    }

    private fun matchesIdentity(
        record: StoredAccount,
        identityType: LocalLoginIdentityType,
        normalizedIdentity: String
    ): Boolean = when (identityType) {
        LocalLoginIdentityType.EMAIL ->
            record.email.equals(normalizedIdentity, ignoreCase = true)
        LocalLoginIdentityType.MOBILE ->
            CountryDialCodes.matchesMobileNumber(record.mobileNumber, normalizedIdentity)
        LocalLoginIdentityType.USERNAME ->
            record.username.equals(normalizedIdentity, ignoreCase = true)
    }

    override suspend fun logout() {
        dataStore.edit { preferences ->
            preferences.remove(ACTIVE_ACCOUNT_ID_KEY)
        }
    }

    private fun parseRecords(raw: String?): List<StoredAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val provider = runCatching {
                        AuthProvider.valueOf(item.optString("provider", AuthProvider.LOCAL.name))
                    }.getOrDefault(AuthProvider.LOCAL)
                    add(
                        StoredAccount(
                            id = id,
                            firstName = item.optString("firstName"),
                            lastName = item.optString("lastName"),
                            email = item.optString("email"),
                            mobileNumber = item.optString("mobileNumber"),
                            username = item.optString("username"),
                            dateOfBirth = item.optString("dateOfBirth"),
                            gender = item.optString("gender"),
                            residentialAddress = item.optString("residentialAddress"),
                            permanentAddress = item.optString("permanentAddress"),
                            provider = provider,
                            passwordHash = item.optString("passwordHash").takeIf { it.isNotBlank() },
                            pinHash = item.optString("pinHash").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeRecords(records: List<StoredAccount>): String {
        val array = JSONArray()
        records.forEach { account ->
            array.put(
                JSONObject().apply {
                    put("id", account.id)
                    put("firstName", account.firstName)
                    put("lastName", account.lastName)
                    put("email", account.email)
                    put("mobileNumber", account.mobileNumber)
                    put("username", account.username)
                    put("dateOfBirth", account.dateOfBirth)
                    put("gender", account.gender)
                    put("residentialAddress", account.residentialAddress)
                    put("permanentAddress", account.permanentAddress)
                    put("provider", account.provider.name)
                    account.passwordHash?.let { put("passwordHash", it) }
                    account.pinHash?.let { put("pinHash", it) }
                }
            )
        }
        return array.toString()
    }

    private data class StoredAccount(
        val id: String,
        val firstName: String,
        val lastName: String,
        val email: String,
        val mobileNumber: String,
        val username: String,
        val dateOfBirth: String,
        val gender: String,
        val residentialAddress: String,
        val permanentAddress: String,
        val provider: AuthProvider,
        val passwordHash: String?,
        val pinHash: String?
    ) {
        fun toDomain(): UserAccount {
            val fullName = listOf(firstName.trim(), lastName.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .ifEmpty { email.ifEmpty { username.ifEmpty { mobileNumber } } }
            return UserAccount(
                id = id,
                firstName = firstName,
                lastName = lastName,
                fullName = fullName,
                email = email,
                mobileNumber = mobileNumber,
                username = username,
                dateOfBirth = dateOfBirth,
                gender = gender,
                residentialAddress = residentialAddress,
                permanentAddress = permanentAddress,
                provider = provider,
                hasPin = !pinHash.isNullOrBlank(),
                hasPassword = !passwordHash.isNullOrBlank()
            )
        }
    }

    private fun parseResetChallenges(raw: String?): List<StoredResetChallenge> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val accountId = item.optString("accountId").takeIf { it.isNotBlank() } ?: continue
                    val kind = item.optString("kind").takeIf { it.isNotBlank() } ?: continue
                    val channel = runCatching {
                        PasswordResetChannel.valueOf(item.optString("channel", PasswordResetChannel.EMAIL.name))
                    }.getOrDefault(PasswordResetChannel.EMAIL)
                    add(
                        StoredResetChallenge(
                            id = id,
                            accountId = accountId,
                            kind = kind,
                            channel = channel,
                            destination = item.optString("destination"),
                            secretHash = item.optString("secretHash"),
                            expiresAtMillis = item.optLong("expiresAtMillis"),
                            attempts = item.optInt("attempts", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeResetChallenges(challenges: List<StoredResetChallenge>): String {
        val array = JSONArray()
        challenges.forEach { challenge ->
            array.put(
                JSONObject().apply {
                    put("id", challenge.id)
                    put("accountId", challenge.accountId)
                    put("kind", challenge.kind)
                    put("channel", challenge.channel.name)
                    put("destination", challenge.destination)
                    put("secretHash", challenge.secretHash)
                    put("expiresAtMillis", challenge.expiresAtMillis)
                    put("attempts", challenge.attempts)
                }
            )
        }
        return array.toString()
    }

    private data class StoredResetChallenge(
        val id: String,
        val accountId: String,
        val kind: String,
        val channel: PasswordResetChannel,
        val destination: String,
        val secretHash: String,
        val expiresAtMillis: Long,
        val attempts: Int
    )

    private companion object {
        val ACCOUNTS_JSON_KEY = stringPreferencesKey("accounts_json")
        val ACTIVE_ACCOUNT_ID_KEY = stringPreferencesKey("active_account_id")
        val LAST_LOCAL_ACCOUNT_ID_KEY = stringPreferencesKey("last_local_account_id")
        val RESET_CHALLENGES_JSON_KEY = stringPreferencesKey("password_reset_challenges_json")
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val PIN_REGEX = Regex("^\\d{4,6}$")
        val OTP_REGEX = Regex("^\\d{6}$")
        val SECURE_RANDOM = SecureRandom()
        const val MIN_PASSWORD_LENGTH = 6
        const val MAX_OTP_ATTEMPTS = 5
        const val RESET_CHALLENGE_TTL_MILLIS = 10 * 60 * 1000L
        const val RESET_KIND_OTP = "otp"
        const val RESET_KIND_TOKEN = "token"
        const val RESET_DEEP_LINK_PREFIX = "finvault://reset-password?token="
    }
}

object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 600_000
    private const val LEGACY_ITERATIONS = 120_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hash(secret: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = derive(secret, salt, ITERATIONS)
        return "$ITERATIONS:${salt.toHex()}:${derived.toHex()}"
    }

    fun verify(secret: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        val parts = storedHash.split(":")
        val iterations: Int
        val saltHex: String
        val hashHex: String
        when (parts.size) {
            2 -> {
                iterations = LEGACY_ITERATIONS
                saltHex = parts[0]
                hashHex = parts[1]
            }
            3 -> {
                iterations = parts[0].toIntOrNull()
                    ?.takeIf { it in MIN_ITERATIONS..MAX_ITERATIONS }
                    ?: return false
                saltHex = parts[1]
                hashHex = parts[2]
            }
            else -> return false
        }
        val salt = saltHex.fromHexOrNull() ?: return false
        val expected = hashHex.fromHexOrNull() ?: return false
        val actual = derive(secret, salt, iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        } catch (numberFormatException: NumberFormatException) {
            AppLog.e("PASSWORD HASHER", "fromHexOrNull :: Invalid hex input", numberFormatException)
            null
        }
    }
}

// --- PreferenceDataStores ---

internal val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Singleton
class ThemePreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context
) : ThemePreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val themeMode: Flow<AppearanceMode> = dataStore.data.map { preferences ->
        appearanceModeFromStoredValue(preferences[THEME_MODE_KEY])
    }

    override suspend fun setThemeMode(mode: AppearanceMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE_KEY] = mode.name }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    }
}

internal fun appearanceModeFromStoredValue(value: String?): AppearanceMode =
    value?.let { storedMode -> AppearanceMode.entries.firstOrNull { it.name == storedMode } }
        ?: AppearanceMode.SYSTEM

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class BudgetPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : BudgetPreferenceRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.settingsDataStore

    override val budgetPreferences: Flow<BudgetPreferences> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(BudgetPreferences.DEFAULT)
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs ->
                    val raw = prefs[key] ?: if (
                        AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], account.id)
                    ) {
                        prefs[BUDGET_PREFERENCES_KEY]
                    } else {
                        null
                    }
                    decodePreferences(raw)
                }
            }
        }

    override suspend fun setBudgetPreferences(preferences: BudgetPreferences) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            prefs[key] = encodePreferences(preferences)
            if (prefs[LEGACY_OWNER_KEY] == null) {
                prefs[LEGACY_OWNER_KEY] = accountId
            }
            if (AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], accountId)) {
                prefs.remove(BUDGET_PREFERENCES_KEY)
            }
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "BUDGET PREFS"
        private const val BASE_KEY_NAME = "budget_preferences_json"
        private val BUDGET_PREFERENCES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("budget_legacy_owner")

        fun encodePreferences(preferences: BudgetPreferences): String =
            JSONObject().apply {
                preferences.monthlyOverallBudget?.let {
                    put("monthlyOverall", it.toPlainString())
                }
                put("cycleStartDay", preferences.normalizedCycleStartDay)
                val categoriesObject = JSONObject()
                preferences.categoryBudgets.forEach { [category, limit] ->
                    categoriesObject.put(category, limit.toPlainString())
                }
                put("categoryBudgets", categoriesObject)
            }.toString()

        fun decodePreferences(raw: String?): BudgetPreferences {
            if (raw.isNullOrBlank()) return BudgetPreferences.DEFAULT
            return try {
                val root = JSONObject(raw)
                val overall = root.optString("monthlyOverall")
                    .toBigDecimalOrNull()
                    ?.takeIf { it > BigDecimal.ZERO }
                val cycleStartDay = root.optInt("cycleStartDay", BudgetPreferences.MIN_CYCLE_DAY)
                    .coerceIn(BudgetPreferences.MIN_CYCLE_DAY, BudgetPreferences.MAX_CYCLE_DAY)
                val categoriesObj = root.optJSONObject("categoryBudgets")
                val categories = buildMap {
                    if (categoriesObj != null) {
                        val keys = categoriesObj.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            val value = categoriesObj.optString(key)
                                .toBigDecimalOrNull()
                                ?.takeIf { it > BigDecimal.ZERO }
                                ?: continue
                            put(key, value)
                        }
                    }
                }
                BudgetPreferences(
                    monthlyOverallBudget = overall,
                    categoryBudgets = categories,
                    cycleStartDay = cycleStartDay,
                )
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodePreferences :: Corrupt budget preferences payload", exception)
                BudgetPreferences.DEFAULT
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class CategoryPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
    private val authRepository: AuthRepository,
) : CategoryPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val categoryPreferences: Flow<CategoryPreferences> =
        authRepository.currentAccount.flatMapLatest { account ->
            if (account == null) {
                flowOf(CategoryPreferences.DEFAULT)
            } else {
                val key = scopedKeyFor(account.id)
                dataStore.data.map { prefs ->
                    val raw = prefs[key] ?: if (
                        AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], account.id)
                    ) {
                        prefs[CATEGORY_PREFERENCES_KEY]
                    } else {
                        null
                    }
                    decodePreferences(raw)
                }
            }
        }

    override suspend fun setCategoryPreferences(preferences: CategoryPreferences) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val key = scopedKeyFor(accountId)
        dataStore.edit { prefs ->
            prefs[key] = encodePreferences(preferences)
            if (prefs[LEGACY_OWNER_KEY] == null) {
                prefs[LEGACY_OWNER_KEY] = accountId
            }
            if (AccountScopeKey.shouldReadLegacyValue(prefs[LEGACY_OWNER_KEY], accountId)) {
                prefs.remove(CATEGORY_PREFERENCES_KEY)
            }
        }
    }

    private fun scopedKeyFor(accountId: String): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    companion object {
        private const val TAG = "CATEGORY PREFS"
        private const val BASE_KEY_NAME = "category_preferences_json"
        private val CATEGORY_PREFERENCES_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("category_legacy_owner")

        fun encodePreferences(preferences: CategoryPreferences): String =
            JSONObject().apply {
                put("customDebit", JSONArray(preferences.customDebitCategories))
                put("customCredit", JSONArray(preferences.customCreditCategories))
                val rulesArray = JSONArray()
                preferences.merchantRules.forEach { rule ->
                    rulesArray.put(
                        JSONObject().apply {
                            put("keyword", rule.keyword)
                            put("category", rule.category)
                            put("type", rule.type.name)
                        },
                    )
                }
                put("rules", rulesArray)
            }.toString()

        fun decodePreferences(raw: String?): CategoryPreferences {
            if (raw.isNullOrBlank()) return CategoryPreferences.DEFAULT
            return try {
                val root = JSONObject(raw)
                val customDebit = root.optJSONArray("customDebit").toStringList()
                val customCredit = root.optJSONArray("customCredit").toStringList()
                val rulesArray = root.optJSONArray("rules")
                val rules = buildList {
                    if (rulesArray != null) {
                        for (index in 0 until rulesArray.length()) {
                            val obj = rulesArray.optJSONObject(index) ?: continue
                            val keyword = obj.optString("keyword").trim()
                            val category = obj.optString("category").trim()
                            val type = runCatching {
                                ImportedTransactionType.valueOf(obj.optString("type"))
                            }.getOrNull() ?: continue
                            if (keyword.isNotEmpty() && category.isNotEmpty()) {
                                add(CategoryRuleOverride(keyword, category, type))
                            }
                        }
                    }
                }
                CategoryPreferences(
                    customDebitCategories = customDebit,
                    customCreditCategories = customCredit,
                    merchantRules = rules,
                )
            } catch (exception: JSONException) {
                AppLog.e(TAG, "decodePreferences :: Corrupt category preferences payload", exception)
                CategoryPreferences.DEFAULT
            }
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            return buildList {
                for (index in 0 until length()) {
                    val value = optString(index).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
    }
}

@Singleton
class CurrencyPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : CurrencyPreferenceRepository {
    private val appContext = context.applicationContext
    private val dataStore = context.settingsDataStore

    override val currencyPreferences: Flow<CurrencyPreferences> = dataStore.data.map { prefs ->
        val currency = SupportedCurrency.fromCode(prefs[CURRENCY_CODE_KEY])
        val baseCurrency = SupportedCurrency.fromCode(prefs[BASE_CURRENCY_CODE_KEY])
        val grouping = NumberGroupingStyle.fromStored(prefs[GROUPING_STYLE_KEY])
            ?: currency.defaultGrouping
        CurrencyPreferences(
            currency = currency,
            groupingStyle = grouping,
            showDecimals = prefs[SHOW_DECIMALS_KEY] ?: true,
            compactSummaries = prefs[COMPACT_SUMMARIES_KEY] ?: false,
            baseCurrency = baseCurrency,
            convertAmounts = prefs[CONVERT_AMOUNTS_KEY] ?: true,
            exchangeRates = decodeRates(prefs[EXCHANGE_RATES_JSON_KEY]),
            ratesUpdatedAtMillis = prefs[RATES_UPDATED_AT_KEY],
        )
    }

    override suspend fun setCurrencyPreferences(preferences: CurrencyPreferences) {
        dataStore.edit { prefs ->
            prefs[CURRENCY_CODE_KEY] = preferences.currency.code
            prefs[BASE_CURRENCY_CODE_KEY] = preferences.baseCurrency.code
            prefs[GROUPING_STYLE_KEY] = preferences.groupingStyle.name
            prefs[SHOW_DECIMALS_KEY] = preferences.showDecimals
            prefs[COMPACT_SUMMARIES_KEY] = preferences.compactSummaries
            prefs[CONVERT_AMOUNTS_KEY] = preferences.convertAmounts
            if (preferences.exchangeRates.isEmpty()) {
                prefs.remove(EXCHANGE_RATES_JSON_KEY)
            } else {
                prefs[EXCHANGE_RATES_JSON_KEY] = encodeRates(preferences.exchangeRates)
            }
            val updatedAt = preferences.ratesUpdatedAtMillis
            if (updatedAt == null) {
                prefs.remove(RATES_UPDATED_AT_KEY)
            } else {
                prefs[RATES_UPDATED_AT_KEY] = updatedAt
            }
        }
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    private fun encodeRates(rates: Map<String, Double>): String {
        val json = JSONObject()
        rates.forEach { [code, value] ->
            if (value.isFinite() && value > 0.0) {
                json.put(code, value)
            }
        }
        return json.toString()
    }

    private fun decodeRates(raw: String?): Map<String, Double> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val json = JSONObject(raw)
            buildMap {
                val keys = json.keys()
                while (keys.hasNext()) {
                    val code = keys.next().uppercase()
                    val value = json.optDouble(code, Double.NaN)
                    if (value.isFinite() && value > 0.0) {
                        put(code, value)
                    }
                }
            }
        } catch (parseException: Exception) {
            AppLog.e("CURRENCY PREFS", "decodeRates :: Failed to parse stored exchange rates", parseException)
            emptyMap()
        }
    }

    private companion object {
        val CURRENCY_CODE_KEY = stringPreferencesKey("currency_code")
        val BASE_CURRENCY_CODE_KEY = stringPreferencesKey("currency_base_code")
        val GROUPING_STYLE_KEY = stringPreferencesKey("currency_grouping_style")
        val SHOW_DECIMALS_KEY = booleanPreferencesKey("currency_show_decimals")
        val COMPACT_SUMMARIES_KEY = booleanPreferencesKey("currency_compact_summaries")
        val CONVERT_AMOUNTS_KEY = booleanPreferencesKey("currency_convert_amounts")
        val EXCHANGE_RATES_JSON_KEY = stringPreferencesKey("currency_exchange_rates_json")
        val RATES_UPDATED_AT_KEY = longPreferencesKey("currency_rates_updated_at")
    }
}

@Singleton
class NotificationPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : NotificationPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val notificationPreferences: Flow<NotificationPreferences> =
        dataStore.data.map { prefs ->
            val initialized = prefs[INITIALIZED_KEY] ?: false
            val enabled = if (!initialized) {
                NotificationPreferences.DEFAULT_ENABLED
            } else {
                prefs[ENABLED_CATEGORIES_KEY]
                    ?.mapNotNull(NotificationCategory::fromStored)
                    ?.toSet()
                    .orEmpty()
            }
            NotificationPreferences(enabledCategories = enabled)
        }

    override suspend fun setNotificationPreferences(preferences: NotificationPreferences) {
        dataStore.edit { prefs ->
            prefs[INITIALIZED_KEY] = true
            prefs[ENABLED_CATEGORIES_KEY] = preferences.enabledCategories.map { it.name }.toSet()
        }
    }

    private companion object {
        val INITIALIZED_KEY = booleanPreferencesKey("notification_categories_initialized")
        val ENABLED_CATEGORIES_KEY = stringSetPreferencesKey("notification_categories_enabled")
    }
}

@Singleton
class PaymentMethodPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : PaymentMethodPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val paymentMethodPreferences: Flow<PaymentMethodPreferences> =
        dataStore.data.map { prefs ->
            val storedEnabled = prefs[ENABLED_METHODS_KEY]
                ?.mapNotNull(PaymentMethodType::fromStored)
                ?.toSet()
                .orEmpty()
                .ifEmpty { PaymentMethodType.entries.toSet() }
            val storedDefault = PaymentMethodType.fromStored(prefs[DEFAULT_METHOD_KEY])
                ?.takeIf { it in storedEnabled }
                ?: PaymentMethodType.entries.first { it in storedEnabled }
            PaymentMethodPreferences(
                enabledMethods = storedEnabled,
                defaultMethod = storedDefault,
            )
        }

    override suspend fun setPaymentMethodPreferences(preferences: PaymentMethodPreferences) {
        dataStore.edit { prefs ->
            prefs[ENABLED_METHODS_KEY] = preferences.enabledMethods.map { it.name }.toSet()
            prefs[DEFAULT_METHOD_KEY] = preferences.defaultMethod.name
        }
    }

    private companion object {
        val ENABLED_METHODS_KEY = stringSetPreferencesKey("payment_methods_enabled")
        val DEFAULT_METHOD_KEY = stringPreferencesKey("payment_method_default")
    }
}

@Singleton
class AppLockPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : AppLockPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val appLockPreferences: Flow<AppLockPreferences> = dataStore.data.map { prefs ->
        AppLockPreferences(
            isEnabled = prefs[ENABLED_KEY] ?: false,
            pinHash = prefs[PIN_HASH_KEY]?.takeIf { it.isNotBlank() },
            useBiometric = prefs[USE_BIOMETRIC_KEY] ?: true,
            autoLockTimeoutSeconds = prefs[TIMEOUT_SECONDS_KEY] ?: 0,
        )
    }

    override suspend fun setAppLockPreferences(preferences: AppLockPreferences) {
        dataStore.edit { prefs ->
            prefs[ENABLED_KEY] = preferences.isEnabled
            val hash = preferences.pinHash?.takeIf { it.isNotBlank() }
            if (hash == null) {
                prefs.remove(PIN_HASH_KEY)
            } else {
                prefs[PIN_HASH_KEY] = hash
            }
            prefs[USE_BIOMETRIC_KEY] = preferences.useBiometric
            prefs[TIMEOUT_SECONDS_KEY] = preferences.autoLockTimeoutSeconds.coerceAtLeast(0)
        }
    }

    private companion object {
        val ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH_KEY = stringPreferencesKey("app_lock_pin_hash")
        val USE_BIOMETRIC_KEY = booleanPreferencesKey("app_lock_use_biometric")
        val TIMEOUT_SECONDS_KEY = intPreferencesKey("app_lock_timeout_seconds")
    }
}
