package com.example.spendwise.domain.workbook

import androidx.annotation.StringRes
import com.example.spendwise.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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
        return transactions.filter { it.date >= cutoff && it.date <= asOfDate }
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
