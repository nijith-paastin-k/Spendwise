package com.example.spendwise.data.workbook

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.workbook.ImportedTransaction
import com.example.spendwise.domain.workbook.WorkbookImportException
import com.example.spendwise.domain.workbook.WorkbookImportFailure
import com.example.spendwise.domain.workbook.WorkbookImportRepository
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
