package com.example.finvault.data.repository

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.finvault.presentation.utils.EmiDao
import com.example.finvault.presentation.utils.EmiInstallmentEntity
import com.example.finvault.presentation.utils.EmiPlanEntity
import com.example.finvault.presentation.utils.LocalEmiDataStore
import com.example.finvault.presentation.utils.LocalNotificationMessageDataStore
import com.example.finvault.presentation.utils.NotificationDao
import com.example.finvault.presentation.utils.NotificationMessageEntity
import com.example.finvault.presentation.utils.RoomLegacyMigrationFlags
import com.example.finvault.presentation.utils.SavingsGoalDao
import com.example.finvault.presentation.utils.SavingsGoalDataStore
import com.example.finvault.presentation.utils.SavingsGoalEntity
import com.example.finvault.presentation.utils.TrackedBillDao
import com.example.finvault.presentation.utils.TrackedBillStateEntity
import com.example.finvault.presentation.utils.TrackedBillsDataStore
import com.example.finvault.presentation.utils.TransactionDao
import com.example.finvault.presentation.utils.TransactionEntity
import com.example.finvault.presentation.utils.WalletDao
import com.example.finvault.presentation.utils.WalletDataStore
import com.example.finvault.presentation.utils.WalletEntity
import com.example.finvault.presentation.utils.RepaymentSchedulePdfParser
import com.example.finvault.presentation.utils.WorkbookFormatException
import com.example.finvault.presentation.utils.XlsxWorkbookParser
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.EmiRepository
import com.example.finvault.domain.model.EmiScheduleDocument
import com.example.finvault.domain.model.EmiScheduleDocumentRepository
import com.example.finvault.domain.model.EmiScheduleImportException
import com.example.finvault.domain.model.EmiScheduleImportFailure
import com.example.finvault.domain.model.ImportedEmiSchedule
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.SavingsGoal
import com.example.finvault.domain.model.SavingsGoalRepository
import com.example.finvault.domain.model.TrackedBillState
import com.example.finvault.domain.model.TrackedBillStatus
import com.example.finvault.domain.model.TrackedBillsRepository
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletRepository
import com.example.finvault.domain.model.WorkbookImportException
import com.example.finvault.domain.model.WorkbookImportFailure
import com.example.finvault.domain.model.WorkbookImportRepository
import com.example.finvault.domain.repository.ImportedSession
import com.example.finvault.domain.repository.ImportedTransactionStore
import com.example.finvault.domain.repository.MergeImportResult
import com.example.finvault.domain.repository.dedupKey
import com.example.finvault.presentation.utils.AccountScopeKey
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.EmiPlan
import com.example.finvault.presentation.utils.FinVaultWidgetUpdater
import com.example.finvault.presentation.utils.PdfTransactionParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.math.BigDecimal
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// --- LocalEmiScheduleDocumentRepository ---

private val Context.emiScheduleDocumentsDataStore by preferencesDataStore(
    name = "emi_schedule_documents",
)

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class LocalEmiScheduleDocumentRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pdfParser: RepaymentSchedulePdfParser,
    private val authRepository: AuthRepository,
) : EmiScheduleDocumentRepository {
    private val dataStore = context.emiScheduleDocumentsDataStore
    private val contentResolver = context.contentResolver
    private val documentsDirectory = File(context.filesDir, DOCUMENTS_DIRECTORY)

    override val documents: Flow<List<EmiScheduleDocument>> = authRepository.currentAccount.flatMapLatest { account ->
        if (account == null) {
            flowOf(emptyList())
        } else {
            val key = scopedKeyFor(account.id)
            dataStore.data.map { preferences ->
                val raw = preferences[key] ?: if (
                    AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], account.id)
                ) {
                    preferences[DOCUMENTS_KEY]
                } else {
                    null
                }
                decodeDocuments(raw).sortedByDescending(EmiScheduleDocument::addedAtMillis)
            }
        }
    }

    override suspend fun importSchedule(uri: String, password: String?): ImportedEmiSchedule =
        withContext(Dispatchers.IO) {
            val parsedUri = uri.toUri()
            val input = try {
                contentResolver.openInputStream(parsedUri)
            } catch (exception: SecurityException) {
                AppLog.e("EMI DOC REPO", "importSchedule :: Permission denied opening PDF", exception)
                throw EmiScheduleImportException(
                    EmiScheduleImportFailure.FILE_UNAVAILABLE,
                    exception,
                )
            }
            val bytes = input?.use(::readPdf)
                ?: throw EmiScheduleImportException(EmiScheduleImportFailure.FILE_UNAVAILABLE)
            if (!bytes.startsWithPdfHeader()) {
                throw EmiScheduleImportException(EmiScheduleImportFailure.UNSUPPORTED_PDF)
            }

            val details = try {
                pdfParser.parse(bytes, password)
            } catch (exception: EmiScheduleImportException) {
                if (exception.reason != EmiScheduleImportFailure.UNSUPPORTED_PDF) {
                    throw exception
                }
                AppLog.e(
                    "EMI DOC REPO",
                    "importSchedule :: Schedule saved without recognized details",
                    exception.cause,
                )
                null
            }
            val document = EmiScheduleDocument(
                id = UUID.randomUUID().toString(),
                fileName = readFileName(parsedUri),
                addedAtMillis = System.currentTimeMillis(),
            )
            if (!documentsDirectory.exists() && !documentsDirectory.mkdirs()) {
                throw IOException("Unable to create the local repayment document directory.")
            }
            val localFile = File(documentsDirectory, "${document.id}.pdf")
            try {
                localFile.writeBytes(bytes)
                val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)
                val key = scopedKeyFor(accountId)
                dataStore.edit { preferences ->
                    val existingRaw = preferences[key] ?: if (
                        AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)
                    ) {
                        preferences[DOCUMENTS_KEY]
                    } else {
                        null
                    }
                    val updated = decodeDocuments(existingRaw) + document
                    preferences[key] = encodeDocuments(updated)
                    if (accountId != null && preferences[LEGACY_OWNER_KEY] == null) {
                        preferences[LEGACY_OWNER_KEY] = accountId
                    }
                    if (key != DOCUMENTS_KEY &&
                        AccountScopeKey.shouldReadLegacyValue(preferences[LEGACY_OWNER_KEY], accountId)
                    ) {
                        preferences.remove(DOCUMENTS_KEY)
                    }
                }
            } catch (exception: Exception) {
                AppLog.e("EMI DOC REPO", "importSchedule :: Failed saving PDF copy", exception)
                if (localFile.exists() && !localFile.delete()) {
                    exception.addSuppressed(IOException("Could not remove the failed local PDF copy."))
                }
                throw exception
            }
            ImportedEmiSchedule(
                document = document,
                details = details ?: com.example.finvault.domain.model.EmiScheduleDetails(),
                detailsRecognized = details != null,
            )
        }

    override suspend fun parseSavedDocument(
        document: EmiScheduleDocument,
    ): com.example.finvault.domain.model.EmiScheduleDetails? = withContext(Dispatchers.IO) {
        val localFile = File(documentsDirectory, "${document.id}.pdf")
        try {
            val canonicalDir = documentsDirectory.canonicalFile
            val canonicalFile = localFile.canonicalFile
            if (canonicalFile.parentFile != canonicalDir || !canonicalFile.isFile) {
                return@withContext null
            }
            pdfParser.parseTextOnly(canonicalFile.readBytes())
        } catch (exception: IOException) {
            AppLog.e("EMI DOC REPO", "parseSavedDocument :: Failed to read saved PDF", exception)
            null
        } catch (exception: SecurityException) {
            AppLog.e("EMI DOC REPO", "parseSavedDocument :: Access denied reading saved PDF", exception)
            null
        }
    }

    override fun documentContentUri(document: EmiScheduleDocument): String? {
        val localFile = File(documentsDirectory, "${document.id}.pdf")
        return try {
            val canonicalDir = documentsDirectory.canonicalFile
            val canonicalFile = localFile.canonicalFile
            if (canonicalFile.parentFile != canonicalDir || !canonicalFile.isFile) {
                return null
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalFile,
            ).toString()
        } catch (ioException: IOException) {
            AppLog.e("EMI DOC REPO", "documentContentUri :: Failed resolving file path", ioException)
            null
        } catch (illegalArgumentException: IllegalArgumentException) {
            AppLog.e("EMI DOC REPO", "documentContentUri :: Invalid FileProvider URI", illegalArgumentException)
            null
        }
    }

    private fun readPdf(input: InputStream): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalBytes = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            totalBytes += count
            if (totalBytes > MAX_PDF_SIZE_BYTES) {
                throw EmiScheduleImportException(EmiScheduleImportFailure.TOO_LARGE)
            }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private fun readFileName(uri: Uri): String {
        val displayName = try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (exception: SecurityException) {
            AppLog.e("EMI DOC REPO", "readFileName :: Permission denied reading display name", exception)
            throw EmiScheduleImportException(
                EmiScheduleImportFailure.FILE_UNAVAILABLE,
                exception,
            )
        }
        val uriName = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.takeIf(String::isNotBlank)
        return displayName?.takeIf(String::isNotBlank)
            ?: uriName
            ?: DEFAULT_FILE_NAME
    }

    private fun ByteArray.startsWithPdfHeader(): Boolean =
        size >= PDF_HEADER.size && PDF_HEADER.indices.all { this[it] == PDF_HEADER[it] }

    private fun encodeDocuments(documents: List<EmiScheduleDocument>): String =
        JSONArray().apply {
            documents.forEach { document ->
                put(
                    JSONObject().apply {
                        put("id", document.id)
                        put("fileName", document.fileName)
                        put("addedAtMillis", document.addedAtMillis)
                    },
                )
            }
        }.toString()

    private fun decodeDocuments(raw: String?): List<EmiScheduleDocument> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = JSONArray(raw)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                val fileName = item.optString("fileName").takeIf(String::isNotBlank) ?: continue
                add(
                    EmiScheduleDocument(
                        id = id,
                        fileName = fileName,
                        addedAtMillis = item.optLong("addedAtMillis"),
                    ),
                )
            }
        }
    }

    private fun scopedKeyFor(accountId: String?): Preferences.Key<String> =
        stringPreferencesKey(AccountScopeKey.scopedPreferenceKey(BASE_KEY_NAME, accountId))

    private companion object {
        const val DOCUMENTS_DIRECTORY = "repayment_schedule_documents"
        const val MAX_PDF_SIZE_BYTES = 20 * 1024 * 1024
        const val DEFAULT_FILE_NAME = "Repayment schedule.pdf"
        const val BASE_KEY_NAME = "documents_json"
        val PDF_HEADER = "%PDF-".toByteArray(Charsets.US_ASCII)
        val DOCUMENTS_KEY = stringPreferencesKey(BASE_KEY_NAME)
        private val LEGACY_OWNER_KEY = stringPreferencesKey("emi_docs_legacy_owner")
    }
}

// --- RoomRepositories ---

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomEmiRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val emiDao: EmiDao,
    private val authRepository: AuthRepository,
    private val legacyStore: LocalEmiDataStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : EmiRepository {
    private val appContext = context.applicationContext
    private val migrationMutex = Mutex()

    override val plans: Flow<List<EmiPlan>> = authRepository.currentAccount.flatMapLatest { account ->
        val accountId = AccountScopeKey.sanitize(account?.id)
        if (accountId == null) {
            flowOf(emptyList())
        } else {
            flow {
                ensureMigrated(accountId)
                emitAll(
                    combine(
                        emiDao.observePlans(accountId),
                        emiDao.observeInstallments(accountId),
                    ) { planEntities, installmentEntities ->
                        val grouped = installmentEntities.groupBy { it.emiPlanId }
                        planEntities.map { plan ->
                            val rows = grouped[plan.id]
                                .orEmpty()
                                .sortedBy { it.number }
                                .map(EmiInstallmentEntity::toDomain)
                            plan.toDomain(rows)
                        }
                    },
                )
            }
        }
    }

    override suspend fun savePlan(plan: EmiPlan) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        val existing = emiDao.getPlanById(accountId, plan.id)
        val sortOrder = existing?.sortOrder ?: (emiDao.minSortOrder(accountId) - 1)
        val planEntity = EmiPlanEntity.fromDomain(accountId, plan, sortOrder)
        val installmentEntities = plan.scheduleInstallments.map { row ->
            EmiInstallmentEntity.fromDomain(accountId, plan.id, row)
        }
        emiDao.savePlanWithInstallments(planEntity, installmentEntities)
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun replaceAllPlans(plans: List<EmiPlan>) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        val planEntities = plans.mapIndexed { index, plan ->
            EmiPlanEntity.fromDomain(accountId, plan, sortOrder = index)
        }
        val installmentEntities = plans.flatMap { plan ->
            plan.scheduleInstallments.map { row ->
                EmiInstallmentEntity.fromDomain(accountId, plan.id, row)
            }
        }
        emiDao.replaceAllForAccount(accountId, planEntities, installmentEntities)
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun deletePlan(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        emiDao.deletePlan(accountId, id)
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    override suspend fun markInstallmentPaid(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        val existingEntity = emiDao.getPlanById(accountId, id) ?: return
        if (existingEntity.paidInstallments >= existingEntity.totalInstallments) return
        val installments = emiDao.getInstallmentsForPlan(accountId, id).map(EmiInstallmentEntity::toDomain)
        val domainPlan = existingEntity.toDomain(installments)
        val completedInstallments = domainPlan.paidInstallments + 1
        val updated = domainPlan.copy(
            paidInstallments = completedInstallments,
            nextDueDate = domainPlan.nextDueDateFor(completedInstallments),
        )
        emiDao.upsertPlan(EmiPlanEntity.fromDomain(accountId, updated, existingEntity.sortOrder))
        FinVaultWidgetUpdater.requestUpdate(appContext)
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_EMIS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_EMIS, accountId)) {
                return@withLock
            }
            if (emiDao.countPlans(accountId) == 0) {
                val legacyPlans = legacyStore.plans.first()
                if (legacyPlans.isNotEmpty()) {
                    val planEntities = legacyPlans.mapIndexed { index, plan ->
                        EmiPlanEntity.fromDomain(accountId, plan, sortOrder = index)
                    }
                    val installmentEntities = legacyPlans.flatMap { plan ->
                        plan.scheduleInstallments.map { row ->
                            EmiInstallmentEntity.fromDomain(accountId, plan.id, row)
                        }
                    }
                    emiDao.replaceAllForAccount(accountId, planEntities, installmentEntities)
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_EMIS, accountId)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomNotificationMessageRepository @Inject constructor(
    private val notificationDao: NotificationDao,
    private val authRepository: AuthRepository,
    private val legacyStore: LocalNotificationMessageDataStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : NotificationMessageRepository {
    private val migrationMutex = Mutex()

    override val messages: Flow<List<NotificationMessage>> =
        authRepository.currentAccount.flatMapLatest { account ->
            val accountId = AccountScopeKey.sanitize(account?.id)
            if (accountId == null) {
                flowOf(emptyList())
            } else {
                flow {
                    ensureMigrated(accountId)
                    emitAll(
                        notificationDao.observeMessages(accountId).map { list ->
                            list.map(NotificationMessageEntity::toDomain)
                        },
                    )
                }
            }
        }

    override suspend fun addMessage(message: NotificationMessage) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        notificationDao.upsertMessage(NotificationMessageEntity.fromDomain(accountId, message))
        notificationDao.trimOverflow(accountId, MAX_STORED_MESSAGES)
    }

    override suspend fun addMessagesIfAbsent(
        messages: List<NotificationMessage>,
    ): List<NotificationMessage> {
        if (messages.isEmpty()) return emptyList()
        val accountId = activeAccountIdOrNull() ?: return emptyList()
        ensureMigrated(accountId)
        val existingIds = notificationDao
            .getExistingIds(accountId, messages.map(NotificationMessage::id))
            .toHashSet()
        val newItems = messages.filter { it.id !in existingIds }
        if (newItems.isEmpty()) return emptyList()
        notificationDao.upsertMessages(
            newItems.map { NotificationMessageEntity.fromDomain(accountId, it) },
        )
        notificationDao.trimOverflow(accountId, MAX_STORED_MESSAGES)
        return newItems
    }

    override suspend fun markAsRead(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        notificationDao.markAsRead(accountId, id)
    }

    override suspend fun markAllAsRead(category: NotificationCategory?) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        if (category == null) {
            notificationDao.markAllAsRead(accountId)
        } else {
            notificationDao.markCategoryAsRead(accountId, category.name)
        }
    }

    override suspend fun moveToCategory(id: String, category: NotificationCategory) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        notificationDao.moveToCategory(accountId, id, category.name)
    }

    override suspend fun deleteMessage(id: String) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        notificationDao.deleteMessage(accountId, id)
    }

    override suspend fun clearCategory(category: NotificationCategory) {
        val accountId = activeAccountIdOrNull() ?: return
        ensureMigrated(accountId)
        notificationDao.clearCategory(accountId, category.name)
    }

    private suspend fun activeAccountIdOrNull(): String? =
        AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id)

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_NOTIFICATIONS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_NOTIFICATIONS, accountId)) {
                return@withLock
            }
            if (notificationDao.countMessages(accountId) == 0) {
                val legacyMessages = legacyStore.messages.first()
                if (legacyMessages.isNotEmpty()) {
                    notificationDao.upsertMessages(
                        legacyMessages.take(MAX_STORED_MESSAGES).map {
                            NotificationMessageEntity.fromDomain(accountId, it)
                        },
                    )
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_NOTIFICATIONS, accountId)
        }
    }

    private companion object {
        const val MAX_STORED_MESSAGES = 200
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomSavingsGoalRepository @Inject constructor(
    private val savingsGoalDao: SavingsGoalDao,
    private val authRepository: AuthRepository,
    private val legacyStore: SavingsGoalDataStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : SavingsGoalRepository {
    private val migrationMutex = Mutex()

    override val goals: Flow<List<SavingsGoal>> = authRepository.currentAccount.flatMapLatest { account ->
        val accountId = AccountScopeKey.sanitize(account?.id)
        if (accountId == null) {
            flowOf(emptyList())
        } else {
            flow {
                ensureMigrated(accountId)
                emitAll(
                    savingsGoalDao.observeGoals(accountId).map { list ->
                        list.map(SavingsGoalEntity::toDomain)
                    },
                )
            }
        }
    }

    override suspend fun saveGoal(goal: SavingsGoal) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        ensureMigrated(accountId)
        val existing = savingsGoalDao.getGoalById(accountId, goal.id)
        val sortOrder = existing?.sortOrder ?: savingsGoalDao.nextSortOrder(accountId)
        savingsGoalDao.upsertGoal(SavingsGoalEntity.fromDomain(accountId, goal, sortOrder))
    }

    override suspend fun contribute(goalId: String, amount: BigDecimal) {
        if (amount <= BigDecimal.ZERO) return
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        ensureMigrated(accountId)
        val existing = savingsGoalDao.getGoalById(accountId, goalId) ?: return
        savingsGoalDao.upsertGoal(existing.copy(savedAmount = existing.savedAmount + amount))
    }

    override suspend fun deleteGoal(goalId: String) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        ensureMigrated(accountId)
        savingsGoalDao.deleteGoal(accountId, goalId)
    }

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_SAVINGS_GOALS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_SAVINGS_GOALS, accountId)) {
                return@withLock
            }
            if (savingsGoalDao.countGoals(accountId) == 0) {
                val legacyGoals = legacyStore.goals.first()
                if (legacyGoals.isNotEmpty()) {
                    savingsGoalDao.upsertGoals(
                        legacyGoals.mapIndexed { index, goal ->
                            SavingsGoalEntity.fromDomain(accountId, goal, sortOrder = index)
                        },
                    )
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_SAVINGS_GOALS, accountId)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomWalletRepository @Inject constructor(
    private val walletDao: WalletDao,
    private val authRepository: AuthRepository,
    private val legacyStore: WalletDataStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : WalletRepository {
    private val migrationMutex = Mutex()

    override val wallets: Flow<List<Wallet>> = authRepository.currentAccount.flatMapLatest { account ->
        val accountId = AccountScopeKey.sanitize(account?.id)
        if (accountId == null) {
            flowOf(emptyList())
        } else {
            flow {
                ensureMigrated(accountId)
                emitAll(walletDao.observeWallets(accountId).map { list -> list.map(WalletEntity::toDomain) })
            }
        }
    }

    override suspend fun saveWallet(wallet: Wallet) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        ensureMigrated(accountId)
        val existing = walletDao.getWalletById(accountId, wallet.id)
        val sortOrder = existing?.sortOrder ?: walletDao.nextSortOrder(accountId)
        walletDao.upsertWallet(WalletEntity.fromDomain(accountId, wallet, sortOrder))
    }

    override suspend fun deleteWallet(walletId: String) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        ensureMigrated(accountId)
        walletDao.deleteWallet(accountId, walletId)
    }

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_WALLETS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_WALLETS, accountId)) {
                return@withLock
            }
            if (walletDao.countWallets(accountId) == 0) {
                val legacyWallets = legacyStore.wallets.first()
                if (legacyWallets.isNotEmpty()) {
                    walletDao.upsertWallets(
                        legacyWallets.mapIndexed { index, wallet ->
                            WalletEntity.fromDomain(accountId, wallet, sortOrder = index)
                        },
                    )
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_WALLETS, accountId)
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RoomTrackedBillsRepository @Inject constructor(
    private val trackedBillDao: TrackedBillDao,
    private val authRepository: AuthRepository,
    private val legacyStore: TrackedBillsDataStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : TrackedBillsRepository {
    private val migrationMutex = Mutex()

    override val states: Flow<Map<String, TrackedBillState>> =
        authRepository.currentAccount.flatMapLatest { account ->
            val accountId = AccountScopeKey.sanitize(account?.id)
            if (accountId == null) {
                flowOf(emptyMap())
            } else {
                flow {
                    ensureMigrated(accountId)
                    emitAll(
                        trackedBillDao.observeStates(accountId).map { list ->
                            list.associate { entity -> entity.merchantKey to entity.toDomain() }
                        },
                    )
                }
            }
        }

    override suspend fun setStatus(merchantKey: String, status: TrackedBillStatus, date: String) {
        val accountId = AccountScopeKey.sanitize(authRepository.currentAccount.first()?.id) ?: return
        val normalizedKey = merchantKey.trim().lowercase(Locale.ROOT)
        if (normalizedKey.isEmpty()) return
        ensureMigrated(accountId)
        if (status == TrackedBillStatus.ACTIVE) {
            trackedBillDao.deleteState(accountId, normalizedKey)
        } else {
            trackedBillDao.upsertState(
                TrackedBillStateEntity.fromDomain(
                    accountId = accountId,
                    state = TrackedBillState(
                        merchantKey = normalizedKey,
                        status = status,
                        lastUpdatedDate = date,
                    ),
                ),
            )
        }
    }

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_TRACKED_BILLS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_TRACKED_BILLS, accountId)) {
                return@withLock
            }
            if (trackedBillDao.countStates(accountId) == 0) {
                val legacyStates = legacyStore.states.first()
                if (legacyStates.isNotEmpty()) {
                    trackedBillDao.upsertStates(
                        legacyStates.values.map { TrackedBillStateEntity.fromDomain(accountId, it) },
                    )
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_TRACKED_BILLS, accountId)
        }
    }
}

// --- TransactionRepositories ---

@Singleton
class RoomImportedTransactionStore @Inject constructor(
    @ApplicationContext context: Context,
    private val transactionDao: TransactionDao,
    private val legacyStore: LocalImportedTransactionStore,
    private val migrationFlags: RoomLegacyMigrationFlags,
) : ImportedTransactionStore {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()
    private val migrationMutex = Mutex()
    private val pendingOps = Channel<suspend () -> Unit>(capacity = Channel.UNLIMITED)
    private val accountGeneration = AtomicLong(0L)

    @Volatile
    private var activeAccountId: String? = null
    private var observeJob: Job? = null

    private val mutableSession = MutableStateFlow(ImportedSession())
    override val session: StateFlow<ImportedSession> = mutableSession.asStateFlow()

    init {
        scope.launch {
            for (op in pendingOps) {
                op()
            }
        }
    }

    override fun setActiveAccount(accountId: String?) {
        val normalized = AccountScopeKey.sanitize(accountId)
        val generation: Long
        synchronized(stateLock) {
            if (activeAccountId == normalized) return
            activeAccountId = normalized
            mutableSession.value = ImportedSession()
            generation = accountGeneration.incrementAndGet()
            observeJob?.cancel()
            observeJob = null
        }
        if (normalized == null) return
        val job = scope.launch {
            ensureMigrated(normalized)
            combine(
                transactionDao.observeTransactions(normalized),
                transactionDao.observeSession(normalized),
            ) { entities, sessionMeta ->
                val transactions = entities.map(TransactionEntity::toDomain)
                ImportedSession(
                    transactions = transactions,
                    sourceName = if (transactions.isEmpty()) null else sessionMeta?.sourceName,
                )
            }.collect { loaded ->
                synchronized(stateLock) {
                    if (activeAccountId == normalized && accountGeneration.get() == generation) {
                        mutableSession.value = loaded
                    }
                }
            }
        }
        synchronized(stateLock) {
            if (activeAccountId == normalized && accountGeneration.get() == generation) {
                observeJob = job
            } else {
                job.cancel()
            }
        }
    }

    override suspend fun readTransactionsForAccount(accountId: String?): List<ImportedTransaction> {
        val normalized = AccountScopeKey.sanitize(accountId) ?: return emptyList()
        synchronized(stateLock) {
            if (activeAccountId == normalized && mutableSession.value.transactions.isNotEmpty()) {
                return mutableSession.value.transactions
            }
        }
        return withContext(Dispatchers.IO) {
            ensureMigrated(normalized)
            transactionDao.getTransactions(normalized).map(TransactionEntity::toDomain)
        }
    }

    override fun setImported(transactions: List<ImportedTransaction>, sourceName: String?) {
        val updated = ImportedSession(
            transactions = transactions,
            sourceName = if (transactions.isEmpty()) null else sourceName,
        )
        val accountId = synchronized(stateLock) {
            mutableSession.value = updated
            activeAccountId
        } ?: return
        enqueueWrite {
            ensureMigrated(accountId)
            transactionDao.replaceSession(
                accountId = accountId,
                transactions = updated.transactions.map { TransactionEntity.fromDomain(accountId, it) },
                sourceName = updated.sourceName,
                updatedAtMillis = System.currentTimeMillis(),
            )
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    override fun mergeImported(
        transactions: List<ImportedTransaction>,
        sourceName: String?,
    ): MergeImportResult {
        var addedCount = 0
        var skippedCount = 0
        var accountAndSession: Pair<String?, ImportedSession>? = null
        synchronized(stateLock) {
            val current = mutableSession.value
            val seenKeys = current.transactions.mapTo(mutableSetOf()) { it.dedupKey() }
            val existingIds = current.transactions.mapTo(mutableSetOf()) { it.id }
            val toAdd = mutableListOf<ImportedTransaction>()
            for (tx in transactions) {
                if (seenKeys.add(tx.dedupKey())) {
                    val uniqueId = if (existingIds.add(tx.id)) tx.id else "merged_${UUID.randomUUID()}"
                    toAdd.add(if (uniqueId == tx.id) tx else tx.copy(id = uniqueId))
                } else {
                    skippedCount++
                }
            }
            addedCount = toAdd.size
            if (toAdd.isNotEmpty()) {
                val mergedTransactions = (current.transactions + toAdd)
                    .sortedByDescending { it.date }
                val mergedSource = current.sourceName?.takeIf { it.isNotBlank() } ?: sourceName
                val next = ImportedSession(
                    transactions = mergedTransactions,
                    sourceName = mergedSource,
                )
                mutableSession.value = next
                accountAndSession = activeAccountId to next
            }
        }
        accountAndSession?.let { [accountId, next] ->
            if (accountId == null) return@let
            enqueueWrite {
                ensureMigrated(accountId)
                transactionDao.replaceSession(
                    accountId = accountId,
                    transactions = next.transactions.map { TransactionEntity.fromDomain(accountId, it) },
                    sourceName = next.sourceName,
                    updatedAtMillis = System.currentTimeMillis(),
                )
                FinVaultWidgetUpdater.requestUpdate(appContext)
            }
        }
        return MergeImportResult(
            addedCount = addedCount,
            skippedDuplicateCount = skippedCount,
        )
    }

    override fun addTransaction(transaction: ImportedTransaction) {
        val accountId = synchronized(stateLock) {
            val current = mutableSession.value
            mutableSession.value = current.copy(
                transactions = (listOf(transaction) + current.transactions)
                    .sortedByDescending { it.date },
            )
            activeAccountId
        } ?: return
        enqueueWrite {
            ensureMigrated(accountId)
            transactionDao.upsertTransaction(TransactionEntity.fromDomain(accountId, transaction))
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    override fun updateTransaction(transaction: ImportedTransaction) {
        val accountId = synchronized(stateLock) {
            val current = mutableSession.value
            val index = current.transactions.indexOfFirst { it.id == transaction.id }
            if (index == -1) return
            val nextList = current.transactions.toMutableList().apply {
                set(index, transaction)
            }.sortedByDescending { it.date }
            mutableSession.value = current.copy(transactions = nextList)
            activeAccountId
        } ?: return
        enqueueWrite {
            ensureMigrated(accountId)
            transactionDao.upsertTransaction(TransactionEntity.fromDomain(accountId, transaction))
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    override fun deleteTransaction(id: String) {
        deleteTransactions(setOf(id))
    }

    override fun deleteTransactions(ids: Set<String>) {
        if (ids.isEmpty()) return
        val snapshot = synchronized(stateLock) {
            val current = mutableSession.value
            val nextList = current.transactions.filterNot { it.id in ids }
            if (nextList.size == current.transactions.size) return
            val nextSource = if (nextList.isEmpty()) null else current.sourceName
            mutableSession.value = ImportedSession(transactions = nextList, sourceName = nextSource)
            activeAccountId to nextList.isEmpty()
        }
        val accountId = snapshot.first ?: return
        val nowEmpty = snapshot.second
        enqueueWrite {
            ensureMigrated(accountId)
            ids.chunked(SQLITE_BIND_LIMIT).forEach { chunk ->
                transactionDao.deleteTransactionsByIds(accountId, chunk)
            }
            if (nowEmpty) {
                transactionDao.deleteSessionForAccount(accountId)
            }
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    override fun recategorizeTransactions(ids: Set<String>, category: String?) {
        if (ids.isEmpty()) return
        val normalizedCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val accountId = synchronized(stateLock) {
            val current = mutableSession.value
            var changed = false
            val nextList = current.transactions.map { tx ->
                if (tx.id in ids && tx.categoryOverride != normalizedCategory) {
                    changed = true
                    tx.copy(categoryOverride = normalizedCategory)
                } else {
                    tx
                }
            }
            if (!changed) return
            mutableSession.value = current.copy(transactions = nextList)
            activeAccountId
        } ?: return
        enqueueWrite {
            ensureMigrated(accountId)
            ids.chunked(SQLITE_BIND_LIMIT).forEach { chunk ->
                transactionDao.updateCategoryForIds(accountId, chunk, normalizedCategory)
            }
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    override fun clear() {
        val accountId = synchronized(stateLock) {
            mutableSession.value = ImportedSession()
            activeAccountId
        } ?: return
        enqueueWrite {
            ensureMigrated(accountId)
            transactionDao.replaceSession(
                accountId = accountId,
                transactions = emptyList(),
                sourceName = null,
                updatedAtMillis = System.currentTimeMillis(),
            )
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    private fun enqueueWrite(block: suspend () -> Unit) {
        pendingOps.trySend(block)
    }

    private suspend fun ensureMigrated(accountId: String) {
        if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_TRANSACTIONS, accountId)) return
        migrationMutex.withLock {
            if (migrationFlags.isMigrated(RoomLegacyMigrationFlags.DOMAIN_TRANSACTIONS, accountId)) {
                return@withLock
            }
            val existingCount = transactionDao.countTransactions(accountId)
            if (existingCount == 0) {
                val legacySession = legacyStore.readLegacySessionSnapshot(accountId)
                if (legacySession != null && legacySession.transactions.isNotEmpty()) {
                    transactionDao.replaceSession(
                        accountId = accountId,
                        transactions = legacySession.transactions.map {
                            TransactionEntity.fromDomain(accountId, it)
                        },
                        sourceName = legacySession.sourceName,
                        updatedAtMillis = System.currentTimeMillis(),
                    )
                }
            }
            migrationFlags.markMigrated(RoomLegacyMigrationFlags.DOMAIN_TRANSACTIONS, accountId)
        }
    }

    private companion object {
        const val SQLITE_BIND_LIMIT = 900
    }
}

@Singleton
class LocalImportedTransactionStore @Inject constructor(
    @ApplicationContext context: Context,
) : ImportedTransactionStore {
    private val appContext = context.applicationContext
    private val filesDir = context.filesDir
    private val legacyFile = File(filesDir, STORAGE_FILE_NAME)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeVersion = AtomicLong(0L)
    private val stateLock = Any()
    private val writeLock = Any()

    @Volatile
    private var activeAccountId: String? = null

    private val mutableSession = MutableStateFlow(ImportedSession())
    override val session: StateFlow<ImportedSession> = mutableSession.asStateFlow()

    override fun setActiveAccount(accountId: String?) {
        val normalized = AccountScopeKey.sanitize(accountId)
        val version = synchronized(stateLock) {
            if (activeAccountId == normalized) return
            activeAccountId = normalized
            mutableSession.value = ImportedSession()
            writeVersion.incrementAndGet()
        }
        if (normalized == null) return
        scope.launch {
            val loaded = synchronized(writeLock) {
                migrateLegacyFileIfNeeded(normalized)
                readSessionFromDisk(normalized)
            }
            if (loaded != null) {
                synchronized(stateLock) {
                    if (activeAccountId == normalized && writeVersion.get() == version) {
                        mutableSession.value = loaded
                    }
                }
            }
        }
    }

    override suspend fun readTransactionsForAccount(accountId: String?): List<ImportedTransaction> {
        val normalized = AccountScopeKey.sanitize(accountId) ?: return emptyList()
        synchronized(stateLock) {
            if (activeAccountId == normalized && mutableSession.value.transactions.isNotEmpty()) {
                return mutableSession.value.transactions
            }
        }
        return withContext(Dispatchers.IO) {
            synchronized(writeLock) {
                migrateLegacyFileIfNeeded(normalized)
                readSessionFromDisk(normalized)?.transactions.orEmpty()
            }
        }
    }

    internal suspend fun readLegacySessionSnapshot(accountId: String?): ImportedSession? {
        val normalized = AccountScopeKey.sanitize(accountId) ?: return null
        return withContext(Dispatchers.IO) {
            synchronized(writeLock) {
                migrateLegacyFileIfNeeded(normalized)
                readSessionFromDisk(normalized)
            }
        }
    }

    override fun setImported(transactions: List<ImportedTransaction>, sourceName: String?) {
        val updated = ImportedSession(
            transactions = transactions,
            sourceName = if (transactions.isEmpty()) null else sourceName,
        )
        commitSession(updated)
    }

    override fun mergeImported(
        transactions: List<ImportedTransaction>,
        sourceName: String?,
    ): MergeImportResult {
        var addedCount = 0
        var skippedCount = 0
        var updatedSession: ImportedSession? = null
        synchronized(stateLock) {
            val current = mutableSession.value
            val seenKeys = current.transactions.mapTo(mutableSetOf()) { it.dedupKey() }
            val existingIds = current.transactions.mapTo(mutableSetOf()) { it.id }
            val toAdd = mutableListOf<ImportedTransaction>()
            for (tx in transactions) {
                if (seenKeys.add(tx.dedupKey())) {
                    val uniqueId = if (existingIds.add(tx.id)) tx.id else "merged_${UUID.randomUUID()}"
                    toAdd.add(if (uniqueId == tx.id) tx else tx.copy(id = uniqueId))
                } else {
                    skippedCount++
                }
            }
            addedCount = toAdd.size
            if (toAdd.isNotEmpty()) {
                val mergedTransactions = (current.transactions + toAdd)
                    .sortedByDescending { it.date }
                val mergedSource = current.sourceName?.takeIf { it.isNotBlank() } ?: sourceName
                val next = ImportedSession(
                    transactions = mergedTransactions,
                    sourceName = mergedSource,
                )
                mutableSession.value = next
                updatedSession = next
            }
        }
        updatedSession?.let { schedulePersist(it) }
        return MergeImportResult(
            addedCount = addedCount,
            skippedDuplicateCount = skippedCount,
        )
    }

    override fun addTransaction(transaction: ImportedTransaction) {
        val updated = synchronized(stateLock) {
            val current = mutableSession.value
            val next = current.copy(
                transactions = (listOf(transaction) + current.transactions)
                    .sortedByDescending { it.date },
            )
            mutableSession.value = next
            next
        }
        schedulePersist(updated)
    }

    override fun updateTransaction(transaction: ImportedTransaction) {
        val updated = synchronized(stateLock) {
            val current = mutableSession.value
            val index = current.transactions.indexOfFirst { it.id == transaction.id }
            if (index == -1) return
            val nextList = current.transactions.toMutableList().apply {
                set(index, transaction)
            }.sortedByDescending { it.date }
            val next = current.copy(transactions = nextList)
            mutableSession.value = next
            next
        }
        schedulePersist(updated)
    }

    override fun deleteTransaction(id: String) {
        deleteTransactions(setOf(id))
    }

    override fun deleteTransactions(ids: Set<String>) {
        if (ids.isEmpty()) return
        val updated = synchronized(stateLock) {
            val current = mutableSession.value
            val nextList = current.transactions.filterNot { it.id in ids }
            if (nextList.size == current.transactions.size) return
            val next = ImportedSession(
                transactions = nextList,
                sourceName = if (nextList.isEmpty()) null else current.sourceName,
            )
            mutableSession.value = next
            next
        }
        schedulePersist(updated)
    }

    override fun recategorizeTransactions(ids: Set<String>, category: String?) {
        if (ids.isEmpty()) return
        val normalizedCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val updated = synchronized(stateLock) {
            val current = mutableSession.value
            var changed = false
            val nextList = current.transactions.map { tx ->
                if (tx.id in ids && tx.categoryOverride != normalizedCategory) {
                    changed = true
                    tx.copy(categoryOverride = normalizedCategory)
                } else {
                    tx
                }
            }
            if (!changed) return
            val next = current.copy(transactions = nextList)
            mutableSession.value = next
            next
        }
        schedulePersist(updated)
    }

    override fun clear() {
        val accountSnapshot = synchronized(stateLock) {
            mutableSession.value = ImportedSession()
            activeAccountId to writeVersion.incrementAndGet()
        }
        val [accountId, version] = accountSnapshot
        scope.launch {
            synchronized(writeLock) {
                if (writeVersion.get() != version) return@synchronized
                deleteSessionFromDisk(accountId)
            }
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    private fun commitSession(updated: ImportedSession) {
        val accountSnapshot = synchronized(stateLock) {
            mutableSession.value = updated
            activeAccountId to writeVersion.incrementAndGet()
        }
        val [accountId, version] = accountSnapshot
        scope.launch {
            synchronized(writeLock) {
                if (writeVersion.get() != version) return@synchronized
                writeSessionToDisk(accountId, updated)
            }
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    private fun schedulePersist(updated: ImportedSession) {
        val accountSnapshot = synchronized(stateLock) {
            activeAccountId to writeVersion.incrementAndGet()
        }
        val [accountId, version] = accountSnapshot
        scope.launch {
            synchronized(writeLock) {
                if (writeVersion.get() != version) return@synchronized
                writeSessionToDisk(accountId, updated)
            }
            FinVaultWidgetUpdater.requestUpdate(appContext)
        }
    }

    private fun storageFileFor(accountId: String?): File =
        File(filesDir, AccountScopeKey.scopedFileName(STORAGE_FILE_PREFIX, "json", accountId))

    private fun tempFileFor(accountId: String?): File =
        File(filesDir, "${AccountScopeKey.scopedFileName(STORAGE_FILE_PREFIX, "json", accountId)}.tmp")

    private fun migrateLegacyFileIfNeeded(accountId: String) {
        val scoped = storageFileFor(accountId)
        if (!scoped.exists() && legacyFile.exists()) {
            if (!legacyFile.renameTo(scoped)) {
                runCatching {
                    legacyFile.copyTo(scoped, overwrite = false)
                    legacyFile.delete()
                }
            }
        }
    }

    private fun readSessionFromDisk(accountId: String?): ImportedSession? {
        val file = storageFileFor(accountId)
        if (!file.exists()) return null
        return try {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            decodeSession(raw)
        } catch (error: Exception) {
            AppLog.e(TAG, "readSessionFromDisk :: Failed to read persisted imported session", error)
            null
        }
    }

    private fun writeSessionToDisk(accountId: String?, session: ImportedSession) {
        val storageFile = storageFileFor(accountId)
        val tempFile = tempFileFor(accountId)
        try {
            if (session.transactions.isEmpty()) {
                deleteSessionFromDisk(accountId)
                return
            }
            val json = encodeSession(session)
            tempFile.writeText(json, Charsets.UTF_8)
            if (!tempFile.renameTo(storageFile)) {
                storageFile.writeText(json, Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (error: IOException) {
            AppLog.e(TAG, "writeSessionToDisk :: Failed to persist imported session", error)
        }
    }

    private fun deleteSessionFromDisk(accountId: String?) {
        val tempFile = tempFileFor(accountId)
        val storageFile = storageFileFor(accountId)
        if (tempFile.exists()) tempFile.delete()
        if (storageFile.exists()) storageFile.delete()
    }

    private fun encodeSession(session: ImportedSession): String {
        val transactionsArray = JSONArray()
        session.transactions.forEach { tx ->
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
        return JSONObject().apply {
            if (session.sourceName != null) {
                put("sourceName", session.sourceName)
            }
            put("transactions", transactionsArray)
        }.toString()
    }

    private fun decodeSession(raw: String): ImportedSession? {
        val root = JSONObject(raw)
        val sourceName = root.optString("sourceName").takeIf { it.isNotBlank() }
        val array = root.optJSONArray("transactions") ?: return null
        val transactions = buildList {
            for (index in 0 until array.length()) {
                val obj = array.optJSONObject(index) ?: continue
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
        if (transactions.isEmpty()) return null
        return ImportedSession(
            transactions = transactions,
            sourceName = sourceName,
        )
    }

    private companion object {
        const val STORAGE_FILE_PREFIX = "imported_session"
        const val STORAGE_FILE_NAME = "imported_session.json"
        const val TAG = "IMPORTED TX STORE"
    }
}

@Singleton
class XlsxWorkbookImportRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : WorkbookImportRepository {
    private val contentResolver: ContentResolver = context.contentResolver
    private val pdfBoxInitialized = AtomicBoolean(false)

    override suspend fun importWorkbook(uri: String): List<ImportedTransaction> =
        withContext(Dispatchers.IO) {
            AppLog.d(TAG, "importWorkbook :: Importing workbook")
            val parsedUri = uri.toUri()
            val bytes = openWorkbookStream(parsedUri).use(InputStream::readBytes)

            try {
                val transactions = if (PdfTransactionParser.isPdf(bytes)) {
                    AppLog.d(TAG, "importWorkbook :: Detected PDF document (${bytes.size} bytes)")
                    parsePdf(bytes)
                } else {
                    XlsxWorkbookParser.parse(ByteArrayInputStream(bytes))
                }
                AppLog.d(TAG, "importWorkbook :: Parsed ${transactions.size} transactions")
                if (transactions.isEmpty()) {
                    throw WorkbookImportException(WorkbookImportFailure.NO_TRANSACTIONS)
                }
                transactions
            } catch (exception: WorkbookImportException) {
                throw exception
            } catch (exception: WorkbookFormatException) {
                AppLog.e(TAG, "importWorkbook :: WorkbookFormatException during parse", exception)
                throw WorkbookImportException(
                    reason = WorkbookImportFailure.INVALID_FORMAT,
                    message = exception.message ?: WorkbookImportFailure.INVALID_FORMAT.defaultMessage,
                    cause = exception
                )
            } catch (exception: IOException) {
                AppLog.e(TAG, "importWorkbook :: IOException during parse", exception)
                throw WorkbookImportException(
                    reason = WorkbookImportFailure.INVALID_FORMAT,
                    message = exception.message ?: WorkbookImportFailure.INVALID_FORMAT.defaultMessage,
                    cause = exception
                )
            }
        }

    private fun parsePdf(bytes: ByteArray): List<ImportedTransaction> {
        if (pdfBoxInitialized.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
        val extractedText = try {
            PDDocument.load(bytes).use { document ->
                val stripper = PDFTextStripper().apply {
                    sortByPosition = true
                }
                stripper.getText(document)
            }
        } catch (exception: InvalidPasswordException) {
            AppLog.e(TAG, "parsePdf :: PDF is password-protected", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.PDF_ENCRYPTED,
                cause = exception
            )
        } catch (exception: IOException) {
            AppLog.e(TAG, "parsePdf :: Failed to read PDF document", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.INVALID_FORMAT,
                message = exception.message ?: WorkbookImportFailure.INVALID_FORMAT.defaultMessage,
                cause = exception
            )
        }

        if (extractedText.isBlank()) {
            AppLog.w(TAG, "parsePdf :: PDF contained no extractable text")
            throw WorkbookImportException(WorkbookImportFailure.PDF_NO_TEXT)
        }
        return PdfTransactionParser.parseText(extractedText)
    }

    private fun openWorkbookStream(uri: Uri): InputStream {
        val isVirtual = isVirtualDocument(uri)
        if (isVirtual) {
            AppLog.d(TAG, "openWorkbookStream :: Document is marked virtual")
            return openVirtualStream(uri)
        }

        return try {
            contentResolver.openInputStream(uri)?.also {
                AppLog.d(TAG, "openWorkbookStream :: Opened stream via openInputStream")
            } ?: run {
                AppLog.w(TAG, "openWorkbookStream :: openInputStream returned null")
                throw WorkbookImportException(WorkbookImportFailure.FILE_UNAVAILABLE)
            }
        } catch (exception: Exception) {
            if (exception is WorkbookImportException) throw exception
            AppLog.e(TAG, "openWorkbookStream :: openInputStream failed", exception)
            if (exception.message?.contains("virtual", ignoreCase = true) == true) {
                openVirtualStream(uri)
            } else {
                throw WorkbookImportException(
                    reason = WorkbookImportFailure.FILE_UNAVAILABLE,
                    message = exception.message ?: WorkbookImportFailure.FILE_UNAVAILABLE.defaultMessage,
                    cause = exception
                )
            }
        }
    }

    private fun isVirtualDocument(uri: Uri): Boolean =
        DocumentsContract.isDocumentUri(context, uri) && try {
            contentResolver.query(
                uri,
                arrayOf(
                    OpenableColumns.DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_FLAGS
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use false
                val mime = cursor.getString(1)
                val flags = if (cursor.isNull(2)) 0 else cursor.getInt(2)
                AppLog.d(TAG, "isVirtualDocument :: Selected document mime=$mime, flags=$flags")
                flags and DocumentsContract.Document.FLAG_VIRTUAL_DOCUMENT != 0
            } ?: false
        } catch (exception: Exception) {
            AppLog.e(TAG, "isVirtualDocument :: Unable to query document metadata", exception)
            false
        }

    private fun openVirtualStream(uri: Uri): InputStream {
        val advertisedTypes = linkedSetOf<String>()
        try {
            contentResolver.getStreamTypes(uri, "*/*")?.let { allTypes ->
                AppLog.d(TAG, "openVirtualStream :: getStreamTypes(*/*): ${allTypes.joinToString()}")
                advertisedTypes.addAll(allTypes)
            }
            SUPPORTED_EXPORT_MIME_TYPES.forEach { supportedType ->
                contentResolver.getStreamTypes(uri, supportedType)?.let { matched ->
                    if (matched.isNotEmpty()) {
                        AppLog.d(TAG, "openVirtualStream :: getStreamTypes($supportedType): ${matched.joinToString()}")
                        advertisedTypes.addAll(matched)
                    }
                }
            }
        } catch (exception: Exception) {
            AppLog.e(TAG, "openVirtualStream :: getStreamTypes failed", exception)
        }

        val candidates = buildList {
            SUPPORTED_EXPORT_MIME_TYPES.forEach { type ->
                if (type in advertisedTypes) add(type)
            }
            advertisedTypes.forEach { type ->
                if (type !in this && (
                        type.contains("spreadsheetml", ignoreCase = true) ||
                            type.contains("csv", ignoreCase = true) ||
                            type.contains("tab-separated", ignoreCase = true) ||
                            type.contains("ms-excel", ignoreCase = true)
                        )
                ) {
                    add(type)
                }
            }
            PREFERRED_DIRECT_EXPORT_TYPES.forEach { type ->
                if (type !in this) add(type)
            }
        }

        candidates.forEach { targetType ->
            try {
                AppLog.d(TAG, "openVirtualStream :: Attempting openTypedAssetFileDescriptor for $targetType")
                val afd = contentResolver.openTypedAssetFileDescriptor(uri, targetType, null)
                if (afd != null) {
                    AppLog.d(TAG, "openVirtualStream :: Opened virtual document as $targetType")
                    return afd.createInputStream()
                }
            } catch (exception: Exception) {
                AppLog.e(TAG, "openVirtualStream :: openTypedAssetFileDescriptor($targetType) failed", exception)
            }
        }

        AppLog.w(TAG, "openVirtualStream :: Unsupported virtual document format (advertised=$advertisedTypes)")
        throw WorkbookImportException(WorkbookImportFailure.VIRTUAL_FILE_UNSUPPORTED)
    }

    private companion object {
        const val TAG = "WORKBOOK IMPORT REPO"

        val PREFERRED_DIRECT_EXPORT_TYPES = listOf(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "text/csv",
            "text/tab-separated-values"
        )

        val SUPPORTED_EXPORT_MIME_TYPES = listOf(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            "application/vnd.ms-excel",
            "text/csv",
            "text/comma-separated-values",
            "text/tab-separated-values",
            "application/csv",
            "text/plain"
        )
    }
}
