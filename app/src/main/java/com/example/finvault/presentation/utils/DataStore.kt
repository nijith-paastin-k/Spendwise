package com.example.finvault.presentation.utils

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.EmiPlan
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.EmiScheduleCalculations
import com.example.finvault.domain.model.EmiScheduleInstallment
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.SavingsGoalRepository
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.TrackedBillsRepository
import com.example.finvault.domain.model.VaultDocument
import com.example.finvault.domain.model.VaultDocumentRepository
import com.example.finvault.domain.model.VaultDocumentType
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletRepository
import com.example.finvault.domain.model.WalletType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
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
                        put("address", doc.address)
                        put("expiryDate", doc.expiryDate)
                        put("networkOrVariant", doc.networkOrVariant)
                        put("chassisNumber", doc.chassisNumber)
                        put("engineNumber", doc.engineNumber)
                        put("vehicleSpecifications", doc.vehicleSpecifications)
                        put("attachmentBase64", doc.attachmentBase64)
                        put("notes", doc.notes)
                        put("ifscCode", doc.ifscCode)
                        put("branchName", doc.branchName)
                        put("upiId", doc.upiId)
                        put("customerId", doc.customerId)
                        put("motherName", doc.motherName)
                        put("fatherName", doc.fatherName)
                        put("motherUid", doc.motherUid)
                        put("fatherUid", doc.fatherUid)
                        put("permanentAddress", doc.permanentAddress)
                        put("dateOfIssue", doc.dateOfIssue)
                        put("birthDateWords", doc.birthDateWords)
                        put("birthIssuingOffice", doc.birthIssuingOffice)
                        put("hscSerialNumber", doc.hscSerialNumber)
                        put("hscDateOfBirth", doc.hscDateOfBirth)
                        put("hscTmrCodeDate", doc.hscTmrCodeDate)
                        put("hscMedium", doc.hscMedium)
                        put("hscGroupCode", doc.hscGroupCode)
                        put("hscTotalMarks", doc.hscTotalMarks)
                        put("hscTotalMarksWords", doc.hscTotalMarksWords)
                        put("hscResult", doc.hscResult)
                        put("hscSubjectsText", doc.hscSubjectsText)
                        put("sslcExamNo", doc.sslcExamNo)
                        put("dlStateCode", doc.dlStateCode)
                        put("dlValidityTr", doc.dlValidityTr)
                        put("dlFirstIssueDate", doc.dlFirstIssueDate)
                        put("dlBloodGroup", doc.dlBloodGroup)
                        put("dlOrganDonor", doc.dlOrganDonor)
                        put("dlAdpvehNo", doc.dlAdpvehNo)
                        put("dlHazardousValidity", doc.dlHazardousValidity)
                        put("dlHillValidity", doc.dlHillValidity)
                        put("dlEmergencyContact", doc.dlEmergencyContact)
                        put("dlClassesText", doc.dlClassesText)
                        put("rcOwnerSerial", doc.rcOwnerSerial)
                        put("rcOwnership", doc.rcOwnership)
                        put("rcEmissionNorms", doc.rcEmissionNorms)
                        put("rcBodyType", doc.rcBodyType)
                        put("rcColor", doc.rcColor)
                        put("rcSeatingCapacity", doc.rcSeatingCapacity)
                        put("rcUnladenWeight", doc.rcUnladenWeight)
                        put("rcCubicCapHpWheelBase", doc.rcCubicCapHpWheelBase)
                        put("rcMfgMonthYear", doc.rcMfgMonthYear)
                        put("rcCylinders", doc.rcCylinders)
                        put("rcFinancier", doc.rcFinancier)
                        put("rcAuthority", doc.rcAuthority)
                        put("bankNominationStatus", doc.bankNominationStatus)
                        put("bankModeOfOperation", doc.bankModeOfOperation)
                        put("bankAccountVariant", doc.bankAccountVariant)
                        put("cardTier", doc.cardTier)
                        put("cardHelpline", doc.cardHelpline)
                        put("cardWebsite", doc.cardWebsite)
                        put("cardBillingInfo", doc.cardBillingInfo)
                        put("panReturnNote", doc.panReturnNote)
                        put("panContactInfo", doc.panContactInfo)
                        put("aadhaarEnrolmentNo", doc.aadhaarEnrolmentNo)
                        put("aadhaarMobile", doc.aadhaarMobile)
                        put("tcAdmissionNo", doc.tcAdmissionNo)
                        put("tcInstitutionSubtitle", doc.tcInstitutionSubtitle)
                        put("tcInstitutionPhone", doc.tcInstitutionPhone)
                        put("tcNationalityReligionCaste", doc.tcNationalityReligionCaste)
                        put("tcDateOfAdmission", doc.tcDateOfAdmission)
                        put("tcDateOfLeaving", doc.tcDateOfLeaving)
                        put("tcClassStudying", doc.tcClassStudying)
                        put("tcQualifiedForPromotion", doc.tcQualifiedForPromotion)
                        put("tcFeesPaid", doc.tcFeesPaid)
                        put("tcReasonForLeaving", doc.tcReasonForLeaving)
                        put("tcConductAndCharacter", doc.tcConductAndCharacter)
                        put("tcStation", doc.tcStation)
                        put("tcIssueDate", doc.tcIssueDate)
                        put("semFolioNo", doc.semFolioNo)
                        put("semInstitutionSubtitle", doc.semInstitutionSubtitle)
                        put("semExamHeading", doc.semExamHeading)
                        put("semGender", doc.semGender)
                        put("semPublicationDate", doc.semPublicationDate)
                        put("semRegulations", doc.semRegulations)
                        put("semCurrentSemester", doc.semCurrentSemester)
                        put("semCreditsRegistered", doc.semCreditsRegistered)
                        put("semCreditsEarned", doc.semCreditsEarned)
                        put("semGradePointsEarned", doc.semGradePointsEarned)
                        put("semCumulativeCredits", doc.semCumulativeCredits)
                        put("semCgpa", doc.semCgpa)
                        put("semMediumOfInstruction", doc.semMediumOfInstruction)
                        put("semDate", doc.semDate)
                        put("ccAuthorityName", doc.ccAuthorityName)
                        put("ccAuthorityTitle", doc.ccAuthorityTitle)
                        put("ccContactEmail", doc.ccContactEmail)
                        put("ccCustomBody", doc.ccCustomBody)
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
                                address = obj.optString("address"),
                                expiryDate = obj.optString("expiryDate"),
                                networkOrVariant = obj.optString("networkOrVariant"),
                                chassisNumber = obj.optString("chassisNumber"),
                                engineNumber = obj.optString("engineNumber"),
                                vehicleSpecifications = obj.optString("vehicleSpecifications"),
                                attachmentBase64 = obj.optString("attachmentBase64"),
                                notes = obj.optString("notes"),
                                ifscCode = obj.optString("ifscCode"),
                                branchName = obj.optString("branchName"),
                                upiId = obj.optString("upiId"),
                                customerId = obj.optString("customerId"),
                                motherName = obj.optString("motherName"),
                                fatherName = obj.optString("fatherName"),
                                motherUid = obj.optString("motherUid"),
                                fatherUid = obj.optString("fatherUid"),
                                permanentAddress = obj.optString("permanentAddress"),
                                dateOfIssue = obj.optString("dateOfIssue"),
                                birthDateWords = obj.optString("birthDateWords"),
                                birthIssuingOffice = obj.optString("birthIssuingOffice"),
                                hscSerialNumber = obj.optString("hscSerialNumber"),
                                hscDateOfBirth = obj.optString("hscDateOfBirth"),
                                hscTmrCodeDate = obj.optString("hscTmrCodeDate"),
                                hscMedium = obj.optString("hscMedium"),
                                hscGroupCode = obj.optString("hscGroupCode"),
                                hscTotalMarks = obj.optString("hscTotalMarks"),
                                hscTotalMarksWords = obj.optString("hscTotalMarksWords"),
                                hscResult = obj.optString("hscResult"),
                                hscSubjectsText = obj.optString("hscSubjectsText"),
                                sslcExamNo = obj.optString("sslcExamNo"),
                                dlStateCode = obj.optString("dlStateCode"),
                                dlValidityTr = obj.optString("dlValidityTr"),
                                dlFirstIssueDate = obj.optString("dlFirstIssueDate"),
                                dlBloodGroup = obj.optString("dlBloodGroup"),
                                dlOrganDonor = obj.optString("dlOrganDonor"),
                                dlAdpvehNo = obj.optString("dlAdpvehNo"),
                                dlHazardousValidity = obj.optString("dlHazardousValidity"),
                                dlHillValidity = obj.optString("dlHillValidity"),
                                dlEmergencyContact = obj.optString("dlEmergencyContact"),
                                dlClassesText = obj.optString("dlClassesText"),
                                rcOwnerSerial = obj.optString("rcOwnerSerial"),
                                rcOwnership = obj.optString("rcOwnership"),
                                rcEmissionNorms = obj.optString("rcEmissionNorms"),
                                rcBodyType = obj.optString("rcBodyType"),
                                rcColor = obj.optString("rcColor"),
                                rcSeatingCapacity = obj.optString("rcSeatingCapacity"),
                                rcUnladenWeight = obj.optString("rcUnladenWeight"),
                                rcCubicCapHpWheelBase = obj.optString("rcCubicCapHpWheelBase"),
                                rcMfgMonthYear = obj.optString("rcMfgMonthYear"),
                                rcCylinders = obj.optString("rcCylinders"),
                                rcFinancier = obj.optString("rcFinancier"),
                                rcAuthority = obj.optString("rcAuthority"),
                                bankNominationStatus = obj.optString("bankNominationStatus"),
                                bankModeOfOperation = obj.optString("bankModeOfOperation"),
                                bankAccountVariant = obj.optString("bankAccountVariant"),
                                cardTier = obj.optString("cardTier"),
                                cardHelpline = obj.optString("cardHelpline"),
                                cardWebsite = obj.optString("cardWebsite"),
                                cardBillingInfo = obj.optString("cardBillingInfo"),
                                panReturnNote = obj.optString("panReturnNote"),
                                panContactInfo = obj.optString("panContactInfo"),
                                aadhaarEnrolmentNo = obj.optString("aadhaarEnrolmentNo"),
                                aadhaarMobile = obj.optString("aadhaarMobile"),
                                tcAdmissionNo = obj.optString("tcAdmissionNo"),
                                tcInstitutionSubtitle = obj.optString("tcInstitutionSubtitle"),
                                tcInstitutionPhone = obj.optString("tcInstitutionPhone"),
                                tcNationalityReligionCaste = obj.optString("tcNationalityReligionCaste"),
                                tcDateOfAdmission = obj.optString("tcDateOfAdmission"),
                                tcDateOfLeaving = obj.optString("tcDateOfLeaving"),
                                tcClassStudying = obj.optString("tcClassStudying"),
                                tcQualifiedForPromotion = obj.optString("tcQualifiedForPromotion"),
                                tcFeesPaid = obj.optString("tcFeesPaid"),
                                tcReasonForLeaving = obj.optString("tcReasonForLeaving"),
                                tcConductAndCharacter = obj.optString("tcConductAndCharacter"),
                                tcStation = obj.optString("tcStation"),
                                tcIssueDate = obj.optString("tcIssueDate"),
                                semFolioNo = obj.optString("semFolioNo"),
                                semInstitutionSubtitle = obj.optString("semInstitutionSubtitle"),
                                semExamHeading = obj.optString("semExamHeading"),
                                semGender = obj.optString("semGender"),
                                semPublicationDate = obj.optString("semPublicationDate"),
                                semRegulations = obj.optString("semRegulations"),
                                semCurrentSemester = obj.optString("semCurrentSemester"),
                                semCreditsRegistered = obj.optString("semCreditsRegistered"),
                                semCreditsEarned = obj.optString("semCreditsEarned"),
                                semGradePointsEarned = obj.optString("semGradePointsEarned"),
                                semCumulativeCredits = obj.optString("semCumulativeCredits"),
                                semCgpa = obj.optString("semCgpa"),
                                semMediumOfInstruction = obj.optString("semMediumOfInstruction"),
                                semDate = obj.optString("semDate"),
                                ccAuthorityName = obj.optString("ccAuthorityName"),
                                ccAuthorityTitle = obj.optString("ccAuthorityTitle"),
                                ccContactEmail = obj.optString("ccContactEmail"),
                                ccCustomBody = obj.optString("ccCustomBody"),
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
