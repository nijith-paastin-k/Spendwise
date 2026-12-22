package com.example.spendwise.data.workbook

import android.content.Context
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.ui.widget.SpendwiseWidgetUpdater
import com.example.spendwise.domain.workbook.ImportedSession
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.ImportedTransactionStore
import com.example.spendwise.domain.workbook.ImportedTransactionType
import com.example.spendwise.domain.workbook.MergeImportResult
import com.example.spendwise.domain.workbook.dedupKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
            SpendwiseWidgetUpdater.requestUpdate(appContext)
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
            SpendwiseWidgetUpdater.requestUpdate(appContext)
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
            SpendwiseWidgetUpdater.requestUpdate(appContext)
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
