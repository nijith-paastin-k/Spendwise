package com.example.spendwise.domain.workbook

import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DisplayTransaction(
    val id: String,
    val description: String,
    val amount: String,
    val date: String,
    val isCredit: Boolean,
    val category: String = "",
)

data class DescriptionSummary(
    val description: String,
    val amount: String,
    val share: Float,
    val count: Int = 1
)

data class CategoryBreakdownItem(
    val category: String,
    val amount: BigDecimal,
    val amountFormatted: String,
    val share: Float,
    val count: Int,
    val items: List<DescriptionSummary> = emptyList()
)

data class PaymentLabelSummary(
    val description: String,
    val amount: String,
    val recordCount: Int
)

data class DailyBreakdown(
    val date: String,
    val dateLabel: String,
    val income: BigDecimal,
    val expense: BigDecimal,
    val incomeFormatted: String,
    val expenseFormatted: String,
    val netMovementFormatted: String,
    val incomeCount: Int,
    val expenseCount: Int,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val itemBreakdown: List<DescriptionSummary>
)

data class PeriodSummary(
    val key: String,
    val label: String,
    val income: BigDecimal,
    val expense: BigDecimal,
    val incomeFormatted: String,
    val expenseFormatted: String,
    val netMovementFormatted: String,
    val incomeCount: Int,
    val expenseCount: Int,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val itemBreakdown: List<DescriptionSummary> = emptyList(),
    val dailyBreakdown: List<DailyBreakdown> = emptyList()
)

data class DailySummary(
    val dateLabel: String,
    val incomeFormatted: String,
    val expenseFormatted: String
)

enum class ExpenseChangeDirection {
    LOWER,
    HIGHER,
    SAME
}

data class MonthComparison(
    val latestLabel: String,
    val previousLabel: String,
    val latestExpenseFormatted: String,
    val previousExpenseFormatted: String,
    val differenceFormatted: String,
    val percentText: String?,
    val direction: ExpenseChangeDirection
)

data class ImportedSummary(
    val hasData: Boolean,
    val transactionCount: Int,
    val dateRangeLabel: String,
    val totalIncomeFormatted: String,
    val totalExpenseFormatted: String,
    val netMovementFormatted: String,
    val latestMonth: PeriodSummary?,
    val previousMonth: PeriodSummary?,
    val monthComparison: MonthComparison?,
    val latestDay: DailySummary?,
    val topDebitDescriptions: List<DescriptionSummary>,
    val latestMonthDebitDescriptions: List<DescriptionSummary>,
    val emiTotalFormatted: String,
    val emiCount: Int,
    val emiGroups: List<PaymentLabelSummary>,
    val recentTransactions: List<DisplayTransaction>,
    val monthlySummaries: List<PeriodSummary> = emptyList(),
    val dailySummaries: List<DailyBreakdown> = emptyList(),
    val overallCategoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val dayCount: Int = 0,
    val monthCount: Int = 0,
    val totalIncome: BigDecimal = BigDecimal.ZERO,
    val totalExpense: BigDecimal = BigDecimal.ZERO,
    val netMovement: BigDecimal = BigDecimal.ZERO,
) {
    companion object {
        private val ZERO_INR = ImportedTransactionAnalytics.formatInr(BigDecimal.ZERO)

        val EMPTY = ImportedSummary(
            hasData = false,
            transactionCount = 0,
            dateRangeLabel = "",
            totalIncomeFormatted = ZERO_INR,
            totalExpenseFormatted = ZERO_INR,
            netMovementFormatted = ZERO_INR,
            latestMonth = null,
            previousMonth = null,
            monthComparison = null,
            latestDay = null,
            topDebitDescriptions = emptyList(),
            latestMonthDebitDescriptions = emptyList(),
            emiTotalFormatted = ZERO_INR,
            emiCount = 0,
            emiGroups = emptyList(),
            recentTransactions = emptyList(),
            monthlySummaries = emptyList(),
            dailySummaries = emptyList(),
            overallCategoryBreakdown = emptyList(),
            dayCount = 0,
            monthCount = 0
        )
    }
}

object ImportedTransactionAnalytics {
    private const val TOP_DESCRIPTIONS_LIMIT = 5

    fun summarize(
        transactions: List<ImportedTransaction>,
        currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    ): ImportedSummary {
        if (transactions.isEmpty()) {
            val zero = CurrencyFormatter.format(BigDecimal.ZERO, currencyPreferences)
            return ImportedSummary.EMPTY.copy(
                totalIncomeFormatted = zero,
                totalExpenseFormatted = zero,
                netMovementFormatted = zero,
                emiTotalFormatted = zero,
            )
        }

        val cleanedTransactions = transactions.map { tx ->
            val cleaned = TransactionDescriptionCleaner.clean(tx.description)
            if (cleaned == tx.description) tx else tx.copy(description = cleaned)
        }

        val allDebits = cleanedTransactions.filter { it.type == ImportedTransactionType.DEBIT }
        val totalIncome = cleanedTransactions
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val totalExpense = allDebits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val netMovement = totalIncome - totalExpense

        val sortedDates = cleanedTransactions.map { it.date }.distinct().sorted()
        val earliestDate = sortedDates.first()
        val latestDate = sortedDates.last()
        val dateRangeLabel = if (earliestDate == latestDate) {
            formatDisplayDate(latestDate)
        } else {
            "${formatShortDate(earliestDate)}–${formatDisplayDate(latestDate)}"
        }

        val dailySummaries = cleanedTransactions
            .groupBy { it.date }
            .toSortedMap(reverseOrder())
            .map { [date, items] -> buildDailyBreakdown(date, items, currencyPreferences) }

        val latestDayBreakdown = dailySummaries.firstOrNull()
        val latestDay = latestDayBreakdown?.let {
            DailySummary(
                dateLabel = formatDayMonthFull(it.date),
                incomeFormatted = CurrencyFormatter.format(it.income, currencyPreferences, allowCompact = true),
                expenseFormatted = CurrencyFormatter.format(it.expense, currencyPreferences, allowCompact = true)
            )
        }

        val monthSummaries = cleanedTransactions
            .groupBy { it.date.take(7) }
            .toSortedMap(reverseOrder())
            .map { [monthKey, items] -> buildPeriodSummary(monthKey, items, currencyPreferences) }
        val latestMonth = monthSummaries.firstOrNull()
        val previousMonth = monthSummaries.getOrNull(1)
        val monthComparison = if ((latestMonth != null) && (previousMonth != null)) {
            buildMonthComparison(latestMonth, previousMonth, currencyPreferences)
        } else {
            null
        }

        val topDebitDescriptions = buildDescriptionSummaries(
            allDebits,
            totalExpense,
            currencyPreferences,
            limit = TOP_DESCRIPTIONS_LIMIT
        )
        val latestMonthDebitDescriptions = if (latestMonth != null) {
            val latestMonthDebits = allDebits.filter { it.date.startsWith(latestMonth.key) }
            buildDescriptionSummaries(
                latestMonthDebits,
                latestMonth.expense,
                currencyPreferences,
                limit = TOP_DESCRIPTIONS_LIMIT
            )
        } else {
            emptyList()
        }

        val overallCategoryBreakdown = buildCategoryBreakdown(allDebits, totalExpense, currencyPreferences)

        val emiDebits = cleanedTransactions.filter {
            it.type == ImportedTransactionType.DEBIT &&
                it.description.contains("EMI", ignoreCase = true)
        }
        val emiTotal = emiDebits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val emiGroups = emiDebits
            .groupBy { it.description.trim().lowercase(Locale.ROOT) }
            .map { [_, items] ->
                val total = items.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
                val label = items.first().description.trim()
                total to PaymentLabelSummary(
                    description = label,
                    amount = CurrencyFormatter.format(total, currencyPreferences),
                    recordCount = items.size
                )
            }
            .sortedByDescending { it.first }
            .map { it.second }

        val recentTransactions = cleanedTransactions
            .sortedByDescending { it.date }
            .take(5)
            .map { item ->
                DisplayTransaction(
                    id = item.id,
                    description = item.description,
                    amount = CurrencyFormatter.format(item.amount, currencyPreferences),
                    date = formatShortDate(item.date),
                    isCredit = item.type == ImportedTransactionType.CREDIT,
                    category = TransactionCategorizer.categorize(item.description, item.type)
                )
            }

        return ImportedSummary(
            hasData = true,
            transactionCount = cleanedTransactions.size,
            dateRangeLabel = dateRangeLabel,
            totalIncomeFormatted = CurrencyFormatter.format(totalIncome, currencyPreferences, allowCompact = true),
            totalExpenseFormatted = CurrencyFormatter.format(totalExpense, currencyPreferences, allowCompact = true),
            netMovementFormatted = CurrencyFormatter.formatSigned(netMovement, currencyPreferences, allowCompact = true),
            latestMonth = latestMonth,
            previousMonth = previousMonth,
            monthComparison = monthComparison,
            latestDay = latestDay,
            topDebitDescriptions = topDebitDescriptions,
            latestMonthDebitDescriptions = latestMonthDebitDescriptions,
            emiTotalFormatted = CurrencyFormatter.format(emiTotal, currencyPreferences, allowCompact = true),
            emiCount = emiDebits.size,
            emiGroups = emiGroups,
            recentTransactions = recentTransactions,
            monthlySummaries = monthSummaries,
            dailySummaries = dailySummaries,
            overallCategoryBreakdown = overallCategoryBreakdown,
            dayCount = dailySummaries.size,
            monthCount = monthSummaries.size,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netMovement = netMovement,
        )
    }

    private fun buildDailyBreakdown(
        date: String,
        items: List<ImportedTransaction>,
        currencyPreferences: CurrencyPreferences,
    ): DailyBreakdown {
        val credits = items.filter { it.type == ImportedTransactionType.CREDIT }
        val debits = items.filter { it.type == ImportedTransactionType.DEBIT }
        val income = credits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val expense = debits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        return DailyBreakdown(
            date = date,
            dateLabel = formatDisplayDate(date),
            income = income,
            expense = expense,
            incomeFormatted = CurrencyFormatter.format(income, currencyPreferences),
            expenseFormatted = CurrencyFormatter.format(expense, currencyPreferences),
            netMovementFormatted = CurrencyFormatter.formatSigned(income - expense, currencyPreferences),
            incomeCount = credits.size,
            expenseCount = debits.size,
            categoryBreakdown = buildCategoryBreakdown(debits, expense, currencyPreferences),
            itemBreakdown = buildDescriptionSummaries(debits, expense, currencyPreferences, limit = null)
        )
    }

    private fun buildPeriodSummary(
        monthKey: String,
        items: List<ImportedTransaction>,
        currencyPreferences: CurrencyPreferences,
    ): PeriodSummary {
        val credits = items.filter { it.type == ImportedTransactionType.CREDIT }
        val debits = items.filter { it.type == ImportedTransactionType.DEBIT }
        val income = credits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val expense = debits.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
        val dailyBreakdown = items
            .groupBy { it.date }
            .toSortedMap(reverseOrder())
            .map { [date, dayItems] -> buildDailyBreakdown(date, dayItems, currencyPreferences) }
        return PeriodSummary(
            key = monthKey,
            label = formatMonthLabel(monthKey),
            income = income,
            expense = expense,
            incomeFormatted = CurrencyFormatter.format(income, currencyPreferences, allowCompact = true),
            expenseFormatted = CurrencyFormatter.format(expense, currencyPreferences, allowCompact = true),
            netMovementFormatted = CurrencyFormatter.formatSigned(income - expense, currencyPreferences, allowCompact = true),
            incomeCount = credits.size,
            expenseCount = debits.size,
            categoryBreakdown = buildCategoryBreakdown(debits, expense, currencyPreferences),
            itemBreakdown = buildDescriptionSummaries(debits, expense, currencyPreferences, limit = null),
            dailyBreakdown = dailyBreakdown
        )
    }

    private fun buildCategoryBreakdown(
        debits: List<ImportedTransaction>,
        totalExpense: BigDecimal,
        currencyPreferences: CurrencyPreferences,
    ): List<CategoryBreakdownItem> {
        if (debits.isEmpty()) return emptyList()
        return debits
            .groupBy { TransactionCategorizer.categorize(it.description, it.type) }
            .map { [category, items] ->
                val sum = items.fold(BigDecimal.ZERO) { acc, item -> acc + item.amount }
                val share = if (totalExpense > BigDecimal.ZERO) {
                    sum.divide(totalExpense, 4, RoundingMode.HALF_UP).toFloat()
                } else {
                    0f
                }
                sum to CategoryBreakdownItem(
                    category = category,
                    amount = sum,
                    amountFormatted = CurrencyFormatter.format(sum, currencyPreferences),
                    share = share.coerceIn(0f, 1f),
                    count = items.size,
                    items = buildDescriptionSummaries(items, sum, currencyPreferences, limit = null)
                )
            }
            .sortedByDescending { it.first }
            .map { it.second }
    }

    private fun buildMonthComparison(
        latest: PeriodSummary,
        previous: PeriodSummary,
        currencyPreferences: CurrencyPreferences,
    ): MonthComparison {
        val delta = latest.expense - previous.expense
        val direction = when {
            delta < BigDecimal.ZERO -> ExpenseChangeDirection.LOWER
            delta > BigDecimal.ZERO -> ExpenseChangeDirection.HIGHER
            else -> ExpenseChangeDirection.SAME
        }
        val absDelta = delta.abs()
        val percentText = if (previous.expense > BigDecimal.ZERO) {
            val pct = absDelta
                .multiply(BigDecimal(100))
                .divide(previous.expense, 1, RoundingMode.HALF_UP)
            "${pct.toPlainString()}%"
        } else {
            null
        }
        return MonthComparison(
            latestLabel = latest.label,
            previousLabel = previous.label,
            latestExpenseFormatted = latest.expenseFormatted,
            previousExpenseFormatted = previous.expenseFormatted,
            differenceFormatted = CurrencyFormatter.format(absDelta, currencyPreferences),
            percentText = percentText,
            direction = direction
        )
    }

    private fun buildDescriptionSummaries(
        debits: List<ImportedTransaction>,
        totalExpense: BigDecimal,
        currencyPreferences: CurrencyPreferences,
        limit: Int?,
    ): List<DescriptionSummary> {
        if (debits.isEmpty()) return emptyList()
        val sorted = debits
            .asSequence()
            .map { tx -> tx to TransactionDescriptionCleaner.extractQuantityAndName(tx.description) }
            .groupBy { pair -> pair.second.name.trim().lowercase(Locale.ROOT) }
            .map { entry ->
                val entries = entry.value
                val sum = entries.fold(BigDecimal.ZERO) { acc, pair -> acc + pair.first.amount }
                val totalQty = entries.sumOf { pair -> pair.second.quantity }
                val displayName = entries
                    .map { pair -> pair.second.name.trim() }
                    .firstOrNull { name -> name.any(Char::isUpperCase) }
                    ?: entries.first().second.name.trim()
                val share = if (totalExpense > BigDecimal.ZERO) {
                    sum.divide(totalExpense, 4, RoundingMode.HALF_UP).toFloat()
                } else {
                    0f
                }
                sum to DescriptionSummary(
                    description = displayName,
                    amount = CurrencyFormatter.format(sum, currencyPreferences),
                    share = share.coerceIn(0f, 1f),
                    count = totalQty
                )
            }
            .sortedByDescending { it.first }
            .map { it.second }
        return if (limit != null) sorted.take(limit) else sorted
    }

    fun formatInr(amount: BigDecimal): String =
        CurrencyFormatter.format(amount, CurrencyPreferences.DEFAULT)

    fun formatShortDate(value: String): String =
        SpendwiseDateFormatter.formatIsoDate(value)

    fun formatDisplayDate(value: String): String =
        SpendwiseDateFormatter.formatIsoDate(value)

    private fun formatDayMonthFull(value: String): String =
        SpendwiseDateFormatter.formatIsoDate(value)

    private fun formatMonthLabel(monthKey: String): String {
        val date = parseMonthKey(monthKey) ?: return monthKey
        return SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(date)
    }

    private fun parseMonthKey(value: String): Date? {
        val parser = SimpleDateFormat("yyyy-MM", Locale.ROOT).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }
    }
}
