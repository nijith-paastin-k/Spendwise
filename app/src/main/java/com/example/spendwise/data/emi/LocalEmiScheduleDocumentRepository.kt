package com.example.spendwise.data.emi

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.spendwise.core.logging.AppLog
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.spendwise.domain.auth.AccountScopeKey
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.emi.EmiScheduleDocument
import com.example.spendwise.domain.emi.EmiScheduleDocumentRepository
import com.example.spendwise.domain.emi.EmiScheduleImportException
import com.example.spendwise.domain.emi.EmiScheduleImportFailure
import com.example.spendwise.domain.emi.ImportedEmiSchedule
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
                details = details ?: com.example.spendwise.domain.emi.EmiScheduleDetails(),
                detailsRecognized = details != null,
            )
        }

    override suspend fun parseSavedDocument(
        document: EmiScheduleDocument,
    ): com.example.spendwise.domain.emi.EmiScheduleDetails? = withContext(Dispatchers.IO) {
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

    private fun readPdf(input: java.io.InputStream): ByteArray {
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
