package com.example.spendwise.data.workbook

import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.workbook.DriveSpreadsheet
import com.example.spendwise.domain.workbook.GoogleDriveRepository
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.WorkbookImportException
import com.example.spendwise.domain.workbook.WorkbookImportFailure
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Singleton
class GoogleDriveWorkbookRepository @Inject constructor() : GoogleDriveRepository {

    override suspend fun listSpreadsheets(accessToken: String): List<DriveSpreadsheet> =
        withContext(Dispatchers.IO) {
            val query =
                "(mimeType='$GOOGLE_SHEET_MIME' or mimeType='$XLSX_MIME' or mimeType='$CSV_MIME') and trashed=false"
            val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
            val encodedFields = URLEncoder.encode(
                "files(id,name,mimeType,modifiedTime)",
                Charsets.UTF_8.name()
            )
            val encodedOrder = URLEncoder.encode("modifiedTime desc", Charsets.UTF_8.name())
            val url =
                "https://www.googleapis.com/drive/v3/files?q=$encodedQuery&fields=$encodedFields&orderBy=$encodedOrder&pageSize=50"

            val responseBytes = executeGet(
                url = url,
                authorizationBearer = accessToken,
                accept = "application/json"
            )
            val json = JSONObject(String(responseBytes, Charsets.UTF_8))
            val files = json.optJSONArray("files") ?: return@withContext emptyList()
            buildList {
                for (index in 0 until files.length()) {
                    val item = files.optJSONObject(index) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = item.optString("name").ifBlank { "Untitled spreadsheet" }
                    val mimeType = item.optString("mimeType")
                    val modifiedTime = item.optString("modifiedTime").takeIf { it.isNotBlank() }
                    add(
                        DriveSpreadsheet(
                            id = id,
                            name = name,
                            mimeType = mimeType,
                            modifiedTime = modifiedTime
                        )
                    )
                }
            }
        }

    override suspend fun importFromDrive(
        accessToken: String,
        file: DriveSpreadsheet
    ): List<ImportedTransaction> = withContext(Dispatchers.IO) {
        val url = if (file.mimeType == GOOGLE_SHEET_MIME) {
            val encodedMime = URLEncoder.encode(XLSX_MIME, Charsets.UTF_8.name())
            "https://www.googleapis.com/drive/v3/files/${file.id}/export?mimeType=$encodedMime"
        } else {
            "https://www.googleapis.com/drive/v3/files/${file.id}?alt=media"
        }

        val bytes = executeGet(
            url = url,
            authorizationBearer = accessToken,
            accept = "*/*"
        )
        parseWorkbookBytes(bytes)
    }

    override suspend fun importFromSheetUrl(url: String): List<ImportedTransaction> =
        withContext(Dispatchers.IO) {
            val spreadsheetId = GoogleSheetUrlParser.extractSpreadsheetId(url)
                ?: throw WorkbookImportException(WorkbookImportFailure.GOOGLE_SHEET_LINK_INVALID)
            val gid = GoogleSheetUrlParser.extractGid(url)

            val primaryUrl = if (gid != null) {
                GoogleSheetUrlParser.buildCsvExportUrl(spreadsheetId, gid)
            } else {
                GoogleSheetUrlParser.buildXlsxExportUrl(spreadsheetId)
            }

            val bytes = executeGet(
                url = primaryUrl,
                authorizationBearer = null,
                accept = "*/*"
            )
            if (looksLikeHtmlPage(bytes)) {
                AppLog.w(TAG, "importFromSheetUrl :: Received HTML instead of spreadsheet; sheet is likely private")
                throw WorkbookImportException(WorkbookImportFailure.DRIVE_ACCESS_DENIED)
            }
            parseWorkbookBytes(bytes)
        }

    private fun parseWorkbookBytes(bytes: ByteArray): List<ImportedTransaction> {
        if (bytes.isEmpty()) {
            throw WorkbookImportException(WorkbookImportFailure.NO_TRANSACTIONS)
        }
        return try {
            ByteArrayInputStream(bytes).use(XlsxWorkbookParser::parse).also { transactions ->
                AppLog.d(TAG, "parseWorkbookBytes :: Parsed ${transactions.size} transactions from Google Drive")
                if (transactions.isEmpty()) {
                    throw WorkbookImportException(WorkbookImportFailure.NO_TRANSACTIONS)
                }
            }
        } catch (exception: WorkbookImportException) {
            throw exception
        } catch (exception: WorkbookFormatException) {
            AppLog.e(TAG, "parseWorkbookBytes :: WorkbookFormatException during Drive parse", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.INVALID_FORMAT,
                message = exception.message ?: WorkbookImportFailure.INVALID_FORMAT.defaultMessage,
                cause = exception
            )
        } catch (exception: IOException) {
            AppLog.e(TAG, "parseWorkbookBytes :: IOException during Drive parse", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.INVALID_FORMAT,
                message = exception.message ?: WorkbookImportFailure.INVALID_FORMAT.defaultMessage,
                cause = exception
            )
        }
    }

    private fun executeGet(
        url: String,
        authorizationBearer: String?,
        accept: String,
        redirectCount: Int = 0
    ): ByteArray {
        val connection = try {
            (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", accept)
                if (authorizationBearer != null) {
                    setRequestProperty("Authorization", "Bearer $authorizationBearer")
                }
            }
        } catch (exception: IOException) {
            AppLog.e(TAG, "executeGet :: Unable to open connection", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.NETWORK_ERROR,
                message = exception.message ?: WorkbookImportFailure.NETWORK_ERROR.defaultMessage,
                cause = exception
            )
        }

        try {
            val statusCode = connection.responseCode
            if (statusCode in REDIRECT_CODES && redirectCount < MAX_REDIRECTS) {
                val location = connection.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    val nextUrl = URL(URL(url), location).toString()
                    val nextAuth = if (nextUrl.startsWith("https://www.googleapis.com/")) {
                        authorizationBearer
                    } else {
                        null
                    }
                    connection.disconnect()
                    return executeGet(nextUrl, nextAuth, accept, redirectCount + 1)
                }
            }

            if (statusCode == HttpURLConnection.HTTP_UNAUTHORIZED ||
                statusCode == HttpURLConnection.HTTP_FORBIDDEN
            ) {
                AppLog.w(TAG, "executeGet :: Drive request denied ($statusCode)")
                throw WorkbookImportException(WorkbookImportFailure.DRIVE_ACCESS_DENIED)
            }

            if (statusCode !in 200..299) {
                AppLog.w(TAG, "executeGet :: Drive request failed ($statusCode)")
                throw WorkbookImportException(WorkbookImportFailure.FILE_UNAVAILABLE)
            }

            return connection.inputStream.use { it.readBytes() }
        } catch (exception: WorkbookImportException) {
            throw exception
        } catch (exception: IOException) {
            AppLog.e(TAG, "executeGet :: Network error during Drive request", exception)
            throw WorkbookImportException(
                reason = WorkbookImportFailure.NETWORK_ERROR,
                message = exception.message ?: WorkbookImportFailure.NETWORK_ERROR.defaultMessage,
                cause = exception
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun looksLikeHtmlPage(bytes: ByteArray): Boolean {
        val prefix = String(bytes.copyOfRange(0, minOf(bytes.size, 256)), Charsets.UTF_8)
            .trimStart()
            .lowercase()
        return prefix.startsWith("<!doctype html") ||
            prefix.startsWith("<html") ||
            prefix.contains("<title>google docs") ||
            prefix.contains("accounts.google.com")
    }

    companion object {
        private const val TAG = "DRIVE WORKBOOK REPO"
        private const val TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        const val GOOGLE_SHEET_MIME = "application/vnd.google-apps.spreadsheet"
        const val XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        const val CSV_MIME = "text/csv"
    }
}
