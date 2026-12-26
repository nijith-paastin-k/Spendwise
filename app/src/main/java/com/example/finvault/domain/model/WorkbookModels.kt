package com.example.finvault.domain.model

import androidx.annotation.StringRes
import com.example.finvault.R
import com.example.finvault.domain.usecase.RecurringBill
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow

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
    FILE_UNAVAILABLE("FinVault could not access that file. Please choose it again."),
    VIRTUAL_FILE_UNSUPPORTED("This Google Sheet can't be read through the file picker. Use Google Drive or Sheet link import."),
    INVALID_FORMAT("This file or its transaction columns could not be read."),
    NO_TRANSACTIONS("No dated credit or debit transactions were found in the selected document."),
    PDF_ENCRYPTED("This PDF is password-protected. Remove the password and try again."),
    PDF_NO_TEXT("No readable text was found in this PDF. Export as Excel (.xlsx) or CSV instead."),
    GOOGLE_SHEET_LINK_INVALID("Enter a valid Google Sheets or Google Drive link."),
    DRIVE_ACCESS_DENIED("Google denied access. For Drive import, authorize the app. For Sheet-link import, set General access to Anyone with the link and Viewer."),
    DRIVE_AUTH_NOT_CONFIGURED("Google has not registered this app for Drive authorization."),
    NETWORK_ERROR("Could not connect to Google Drive. Check your internet connection.")
}

class WorkbookImportException(
    val reason: WorkbookImportFailure,
    message: String = reason.defaultMessage,
    cause: Throwable? = null
) : Exception(message, cause)

enum class TrackedBillStatus {
    ACTIVE,
    PAID,
    SKIPPED,
    DISMISSED;

    companion object {
        fun fromStored(value: String?): TrackedBillStatus =
            entries.firstOrNull { it.name == value } ?: ACTIVE
    }
}

data class TrackedBillState(
    val merchantKey: String,
    val status: TrackedBillStatus,
    val lastUpdatedDate: String = "",
)

fun RecurringBill.billKey(): String =
    merchantName.trim().lowercase(Locale.ROOT)

interface TrackedBillsRepository {
    val states: Flow<Map<String, TrackedBillState>>
    suspend fun setStatus(merchantKey: String, status: TrackedBillStatus, date: String)
}

enum class AnalysisDateRange(
    @StringRes val labelRes: Int,
    val monthsBack: Int?,
) {
    ALL(R.string.analysis_range_all, null),
    LAST_1M(R.string.analysis_range_1m, 1),
    LAST_3M(R.string.analysis_range_3m, 3),
    LAST_6M(R.string.analysis_range_6m, 6),
    LAST_1Y(R.string.analysis_range_1y, 12),
    CUSTOM(R.string.analysis_range_custom, null),
}

object AnalysisFilter {
    fun filterByDateRange(
        transactions: List<ImportedTransaction>,
        range: AnalysisDateRange,
        asOfDate: String = todayIsoDate(),
        customStartDate: String? = null,
        customEndDate: String? = null,
    ): List<ImportedTransaction> {
        if (transactions.isEmpty()) return emptyList()
        if (range == AnalysisDateRange.CUSTOM) {
            val start = customStartDate?.trim()?.takeIf { it.length == 10 }
            val end = customEndDate?.trim()?.takeIf { it.length == 10 }
            if (start == null && end == null) return transactions
            return transactions.filter { tx ->
                (start == null || tx.date >= start) && (end == null || tx.date <= end)
            }
        }
        val monthsBack = range.monthsBack ?: return transactions
        val cutoff = subtractMonthsIsoDate(asOfDate, monthsBack) ?: return transactions
        return transactions.filter { it.date in cutoff..asOfDate }
    }

    internal fun subtractMonthsIsoDate(isoDate: String, monthsBack: Int): String? {
        val parser = SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = runCatching { parser.parse(isoDate) }.getOrNull() ?: return null
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
            time = parsed
            add(Calendar.MONTH, -monthsBack)
        }
        return parser.format(calendar.time)
    }

    fun todayIsoDate(): String =
        SimpleDateFormat(DATE_PATTERN, Locale.ROOT).format(Date())

    private const val DATE_PATTERN = "yyyy-MM-dd"
}
