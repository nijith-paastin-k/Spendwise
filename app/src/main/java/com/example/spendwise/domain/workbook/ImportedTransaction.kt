package com.example.spendwise.domain.workbook

import java.math.BigDecimal
import java.util.Locale

enum class ImportedTransactionType {
    CREDIT,
    DEBIT
}

data class ImportedTransaction(
    val id: String,
    val date: String,
    val description: String,
    val amount: BigDecimal,
    val type: ImportedTransactionType,
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val paymentMethod: String? = null,
    val categoryOverride: String? = null,
    val walletId: String? = null
)

object TransactionMetadata {
    fun parseTags(raw: String): List<String> =
        raw.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }

    fun formatTags(tags: List<String>): String =
        tags.filter { it.isNotBlank() }.joinToString(", ")
}

data class DriveSpreadsheet(
    val id: String,
    val name: String,
    val mimeType: String,
    val modifiedTime: String? = null
)

interface WorkbookImportRepository {
    suspend fun importWorkbook(uri: String): List<ImportedTransaction>
}

interface GoogleDriveRepository {
    suspend fun listSpreadsheets(accessToken: String): List<DriveSpreadsheet>
    suspend fun importFromDrive(accessToken: String, file: DriveSpreadsheet): List<ImportedTransaction>
    suspend fun importFromSheetUrl(url: String): List<ImportedTransaction>
}

enum class WorkbookImportFailure(val defaultMessage: String) {
    FILE_UNAVAILABLE("SpendWise could not access that file. Please choose it again."),
    VIRTUAL_FILE_UNSUPPORTED("This Google Sheet can't be read through the file picker. Use Google Drive or Sheet link import."),
    INVALID_FORMAT("This file or its transaction columns could not be read."),
    NO_TRANSACTIONS("No dated credit or debit transactions were found in the selected document."),
    PDF_ENCRYPTED("This PDF is password-protected. Remove the password and try again."),
    PDF_NO_TEXT("No readable text was found in this PDF. Export as Excel (.xlsx) or CSV instead."),
    GOOGLE_SHEET_LINK_INVALID("Enter a valid Google Sheets or Google Drive link."),
    DRIVE_ACCESS_DENIED("Access was denied. Allow Drive access or check Sheet sharing settings."),
    DRIVE_AUTH_NOT_CONFIGURED("Google Drive sign-in is not configured for this build yet."),
    NETWORK_ERROR("Could not connect to Google Drive. Check your internet connection.")
}

class WorkbookImportException(
    val reason: WorkbookImportFailure,
    message: String = reason.defaultMessage,
    cause: Throwable? = null
) : Exception(message, cause)
