package com.example.spendwise.domain.workbook

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class RecurringCadence {
    WEEKLY,
    MONTHLY,
    QUARTERLY,
}

data class RecurringBill(
    val merchantName: String,
    val averageAmount: BigDecimal,
    val lastPaidDate: String,
    val nextExpectedDate: String,
    val occurrenceCount: Int,
    val cadence: RecurringCadence,
    val estimatedAnnualCost: BigDecimal,
)

object RecurringBillsDetector {
    fun detect(transactions: List<ImportedTransaction>): List<RecurringBill> {
        val debits = transactions.filter { it.type == ImportedTransactionType.DEBIT }
        if (debits.size < 2) return emptyList()

        val grouped = debits
            .mapNotNull { tx ->
                val dayMillis = parseUtcDateMillis(tx.date) ?: return@mapNotNull null
                val cleaned = TransactionDescriptionCleaner.clean(tx.description)
                val merchantKey = cleaned
                    .lowercase(Locale.ROOT)
                    .replace(NON_LETTER_REGEX, " ")
                    .trim()
                    .replace(WHITESPACE_REGEX, " ")
                if (merchantKey.length < 3) return@mapNotNull null
                MerchantOccurrence(
                    key = merchantKey,
                    displayName = cleaned.trim(),
                    date = tx.date,
                    millis = dayMillis,
                    amount = tx.amount,
                )
            }
            .groupBy { it.key }

        return grouped.values.mapNotNull(::evaluateGroup)
            .sortedByDescending { it.estimatedAnnualCost }
    }

    private fun evaluateGroup(occurrences: List<MerchantOccurrence>): RecurringBill? {
        val uniqueByDate = occurrences
            .groupBy { it.date }
            .mapValues { entry ->
                entry.value.maxByOrNull { it.amount }!!
            }
            .values
            .sortedBy { it.millis }
        if (uniqueByDate.size < 2) return null

        val sortedAmounts = uniqueByDate.map { it.amount }.sorted()
        val medianAmount = sortedAmounts[sortedAmounts.size / 2]
        if (medianAmount <= BigDecimal.ZERO) return null
        val amountsConsistent = uniqueByDate.all { occurrence ->
            val diff = occurrence.amount.subtract(medianAmount).abs()
            val ratio = diff.divide(medianAmount, 4, RoundingMode.HALF_UP).toDouble()
            ratio <= MAX_AMOUNT_VARIANCE_RATIO
        }
        if (!amountsConsistent) return null

        val intervalsDays = uniqueByDate
            .zipWithNext { first, second ->
                TimeUnit.MILLISECONDS.toDays(second.millis - first.millis)
            }
            .sorted()
        val medianIntervalDays = intervalsDays[intervalsDays.size / 2]
        val cadence = when (medianIntervalDays) {
            in 5L..9L -> RecurringCadence.WEEKLY
            in 23L..38L -> RecurringCadence.MONTHLY
            in 80L..105L -> RecurringCadence.QUARTERLY
            else -> return null
        }

        val averageInterval = intervalsDays.average()
        val isRegular = intervalsDays.all { days ->
            abs(days - averageInterval) <= when (cadence) {
                RecurringCadence.WEEKLY -> 3.0
                RecurringCadence.MONTHLY -> 8.0
                RecurringCadence.QUARTERLY -> 15.0
            }
        }
        if (!isRegular) return null

        val averageAmount = uniqueByDate
            .fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
            .divide(BigDecimal(uniqueByDate.size), 2, RoundingMode.HALF_UP)

        val latest = uniqueByDate.last()
        val nextExpectedDate = addCadence(latest.millis, cadence)
        val annualMultiplier = when (cadence) {
            RecurringCadence.WEEKLY -> WEEKS_PER_YEAR
            RecurringCadence.MONTHLY -> MONTHS_PER_YEAR
            RecurringCadence.QUARTERLY -> QUARTERS_PER_YEAR
        }
        val estimatedAnnualCost = averageAmount.multiply(annualMultiplier)

        val displayName = occurrences
            .map { it.displayName }
            .firstOrNull { name -> name.any(Char::isUpperCase) }
            ?: latest.displayName

        return RecurringBill(
            merchantName = displayName,
            averageAmount = averageAmount,
            lastPaidDate = latest.date,
            nextExpectedDate = nextExpectedDate,
            occurrenceCount = uniqueByDate.size,
            cadence = cadence,
            estimatedAnnualCost = estimatedAnnualCost,
        )
    }

    private fun parseUtcDateMillis(value: String): Long? {
        if (value.length != 10) return null
        val parser = SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val pos = ParsePosition(0)
        return parser.parse(value, pos)?.takeIf { pos.index == value.length }?.time
    }

    private fun addCadence(millis: Long, cadence: RecurringCadence): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT).apply {
            timeInMillis = millis
            when (cadence) {
                RecurringCadence.WEEKLY -> add(Calendar.DAY_OF_YEAR, 7)
                RecurringCadence.MONTHLY -> add(Calendar.MONTH, 1)
                RecurringCadence.QUARTERLY -> add(Calendar.MONTH, 3)
            }
        }
        return SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(calendar.time)
    }

    private data class MerchantOccurrence(
        val key: String,
        val displayName: String,
        val date: String,
        val millis: Long,
        val amount: BigDecimal,
    )

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private const val MAX_AMOUNT_VARIANCE_RATIO = 0.25
    private val NON_LETTER_REGEX = Regex("""[^a-z\s]""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val WEEKS_PER_YEAR = BigDecimal("52")
    private val MONTHS_PER_YEAR = BigDecimal("12")
    private val QUARTERS_PER_YEAR = BigDecimal("4")
}
