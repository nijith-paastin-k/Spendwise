package com.example.finvault.domain.usecase

import com.example.finvault.presentation.utils.FinVaultDateFormatter
import com.example.finvault.domain.model.AnalysisFilter
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.presentation.utils.CurrencyFormatter
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs

// --- CashFlowForecast ---

data class CashFlowForecastSnapshot(
    val cycleWindow: BudgetCycleWindow,
    val spentInCycle: BigDecimal,
    val incomeInCycle: BigDecimal,
    val remainingBudget: BigDecimal?,
    val safePerDay: BigDecimal?,
    val projectedEndOfCycleSpend: BigDecimal,
    val isOverBudget: Boolean,
    val hasBudget: Boolean,
)

object CashFlowForecast {
    fun calculate(
        transactions: List<ImportedTransaction>,
        budgetPreferences: BudgetPreferences,
        activeMonthlyEmi: BigDecimal = BigDecimal.ZERO,
        asOfDate: String = AnalysisFilter.todayIsoDate(),
    ): CashFlowForecastSnapshot {
        val window = BudgetAlertEvaluator.computeCycleWindow(
            asOfDate = asOfDate,
            cycleStartDay = budgetPreferences.normalizedCycleStartDay,
        )
        val inCycle = transactions.filter { tx ->
            tx.date >= window.startDate && tx.date <= window.endDate
        }
        val spent = inCycle
            .filter { it.type == ImportedTransactionType.DEBIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val income = inCycle
            .filter { it.type == ImportedTransactionType.CREDIT }
            .fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }

        val dailyBurnRate = if (window.daysElapsed > 0) {
            spent.divide(BigDecimal(window.daysElapsed), 4, RoundingMode.HALF_UP)
        } else {
            BigDecimal.ZERO
        }
        val projectedSpend = dailyBurnRate
            .multiply(BigDecimal(window.totalDays))
            .setScale(2, RoundingMode.HALF_UP)

        val overallBudget = budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }
        val remainingBudget = overallBudget?.let { limit -> limit - spent - activeMonthlyEmi.coerceAtLeast(BigDecimal.ZERO) }
        val safePerDay = remainingBudget?.let { remaining ->
            remaining.divide(BigDecimal(window.daysRemaining.coerceAtLeast(1)), 2, RoundingMode.HALF_UP)
        }

        return CashFlowForecastSnapshot(
            cycleWindow = window,
            spentInCycle = spent,
            incomeInCycle = income,
            remainingBudget = remainingBudget,
            safePerDay = safePerDay,
            projectedEndOfCycleSpend = projectedSpend,
            isOverBudget = remainingBudget != null && remainingBudget < BigDecimal.ZERO,
            hasBudget = overallBudget != null,
        )
    }
}

// --- RecurringBillsDetector ---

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

// --- TransactionCategorizer ---

object TransactionCategorizer {
    @Volatile
    private var activePreferences: CategoryPreferences = CategoryPreferences.DEFAULT

    fun updatePreferences(preferences: CategoryPreferences) {
        activePreferences = preferences
    }
    private data class CategoryRule(
        val name: String,
        val regex: Regex,
    )

    @Suppress("SpellCheckingInspection")
    private val DEBIT_RULES = listOf(
        CategoryRule(
            name = "Food & Drinks",
            regex = wordRegex(
                "tea", "coffee", "chai", "snack", "snacks", "breakfast", "lunch", "dinner",
                "meal", "meals", "food", "hotel", "restaurant", "cafe", "bakery", "sweet",
                "sweets", "juice", "water", "milkshake", "biryani", "dosa", "idli", "vada",
                "pizza", "burger", "swiggy", "zomato", "kfc", "mcdonald", "mcdonalds",
                "dominos", "canteen", "tiffin", "soda", "parotta", "noodles"
            )
        ),
        CategoryRule(
            name = "Bills & Recharge",
            regex = wordRegex(
                "recharge", "jio", "airtel", "vi", "vodafone", "bsnl", "electricity",
                "eb", "power", "gas", "cylinder", "broadband", "wifi", "internet",
                "dth", "cable", "bill", "bills", "mobile", "postpaid", "prepaid", "utility"
            )
        ),
        CategoryRule(
            name = "Groceries",
            regex = wordRegex(
                "grocery", "groceries", "vegetable", "vegetables", "veg", "fruit", "fruits",
                "milk", "curd", "bread", "egg", "eggs", "rice", "oil", "sugar", "salt",
                "provision", "provisions", "mart", "supermarket", "dmart", "bigbasket",
                "blinkit", "zepto", "instamart", "kirana", "meat", "chicken", "fish"
            )
        ),
        CategoryRule(
            name = "Transport & Fuel",
            regex = wordRegex(
                "petrol", "diesel", "fuel", "auto", "cab", "taxi", "uber", "ola", "rapido",
                "bus", "train", "metro", "flight", "ticket", "tickets", "toll", "parking",
                "bike", "car", "travel", "irctc", "redbus", "fare", "transport"
            )
        ),
        CategoryRule(
            name = "EMI & Loans",
            regex = wordRegex(
                "emi", "loan", "loans", "installment", "installments", "repayment",
                "bajaj", "finserv", "finance"
            )
        ),
        CategoryRule(
            name = "Rent & Housing",
            regex = wordRegex(
                "rent", "pg", "hostel", "maintenance", "house", "flat", "apartment", "lease"
            )
        ),
        CategoryRule(
            name = "Shopping",
            regex = wordRegex(
                "amazon", "flipkart", "myntra", "ajio", "meesho", "shop", "shopping",
                "store", "mall", "clothes", "clothing", "dress", "shirt", "pant", "pants",
                "shoe", "shoes", "watch", "phone", "electronics", "gift", "salon", "barber"
            )
        ),
        CategoryRule(
            name = "Health & Medical",
            regex = wordRegex(
                "medical", "medicine", "medicines", "pharmacy", "apollo", "hospital",
                "clinic", "doctor", "lab", "test", "health", "dental", "tablet", "tablets",
                "gym", "fitness"
            )
        ),
        CategoryRule(
            name = "Entertainment",
            regex = wordRegex(
                "movie", "movies", "cinema", "bookmyshow", "netflix", "prime", "hotstar",
                "spotify", "youtube", "game", "games", "subscription", "party", "outing"
            )
        ),
        CategoryRule(
            name = "Transfers & Cash",
            regex = wordRegex(
                "upi", "transfer", "sent", "neft", "imps", "rtgs", "withdraw", "withdrawal",
                "atm", "cash", "friend", "family", "bank", "fee", "charge", "charges", "tax"
            )
        )
    )

    private val CREDIT_RULES = listOf(
        CategoryRule(
            name = "Salary",
            regex = wordRegex("salary", "payroll", "wages", "stipend")
        ),
        CategoryRule(
            name = "Refund & Cashback",
            regex = wordRegex("refund", "cashback", "reversal", "reimbursement", "reward")
        ),
        CategoryRule(
            name = "Interest & Dividend",
            regex = wordRegex("interest", "dividend", "bonus")
        ),
        CategoryRule(
            name = "Income",
            regex = wordRegex("income", "deposit", "received", "credit", "credited")
        )
    )

    fun categorize(
        transaction: ImportedTransaction,
        preferences: CategoryPreferences = activePreferences,
    ): String {
        val manual = transaction.categoryOverride?.trim()?.takeIf { it.isNotEmpty() }
        if (manual != null) return manual
        return categorize(transaction.description, transaction.type, preferences)
    }

    fun categorize(
        description: String,
        type: ImportedTransactionType,
        preferences: CategoryPreferences = activePreferences,
    ): String {
        val cleaned = TransactionDescriptionCleaner.clean(description)
        val normalized = cleaned.lowercase(Locale.ROOT)
        val overrideMatch = preferences.merchantRules
            .filter { it.type == type && it.keyword.isNotBlank() }
            .sortedByDescending { it.keyword.length }
            .firstOrNull { rule -> normalized.contains(rule.keyword.lowercase(Locale.ROOT)) }
        if (overrideMatch != null) {
            return overrideMatch.category
        }
        if (type == ImportedTransactionType.CREDIT) {
            return CREDIT_RULES.firstOrNull { it.regex.containsMatchIn(normalized) }?.name
                ?: "Income"
        }
        return DEBIT_RULES.firstOrNull { it.regex.containsMatchIn(normalized) }?.name
            ?: "Other"
    }

    private fun wordRegex(vararg keywords: String): Regex =
        Regex(
            keywords.joinToString(
                separator = "|",
                prefix = """\b(?:""",
                postfix = """)\b""",
            ),
            RegexOption.IGNORE_CASE,
        )
}

// --- ImportedTransactionAnalytics ---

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
                    category = TransactionCategorizer.categorize(item)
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
            .groupBy { TransactionCategorizer.categorize(it) }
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
        FinVaultDateFormatter.formatIsoDate(value)

    fun formatDisplayDate(value: String): String =
        FinVaultDateFormatter.formatIsoDate(value)

    private fun formatDayMonthFull(value: String): String =
        FinVaultDateFormatter.formatIsoDate(value)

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

// --- TransactionDescriptionCleaner ---

object TransactionDescriptionCleaner {
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    private val EXPLICIT_SERIAL_PREFIX_REGEX = Regex(
        """^(?:(?:s\.?\s*no|sl\.?\s*no|sr\.?\s*no|serial(?:\s*(?:no|num|number))?)\.?\s*#?\s*\d+|#\s*\d+)(?:\s*[,:\-|·/.)]+\s*|\s+)""",
        RegexOption.IGNORE_CASE
    )

    private val DELIMITED_LEADING_SERIAL_REGEX = Regex(
        """^\d{1,6}\s*[.):\-|·/]+\s*"""
    )

    private val LEADING_WEEKDAY_REGEX = Regex(
        """^(?:monday|mon|tuesday|tues|tue|wednesday|wed|thursday|thurs|thur|thu|friday|fri|saturday|sat|sunday|sun)(?:\s*[,:\-|·/]+\s*|\s+)""",
        RegexOption.IGNORE_CASE
    )

    private val DOUBLE_LEADING_NUMBER_REGEX = Regex(
        """^\d{1,6}\s+(?=\d{1,3}\s+[A-Za-z])"""
    )

    private val NUMBER_AFTER_WEEKDAY_REGEX = Regex(
        """^(\d{1,6})\s+(.+)$"""
    )

    private val LEADING_QUANTITY_REGEX = Regex(
        """^(\d{1,3})\s*([xX*×]?)\s+(.+)$"""
    )

    private val LEADING_COMPACT_MULTIPLIER_REGEX = Regex(
        """^(\d{1,3})([xX*×])(.+)$"""
    )

    private val TRAILING_QUANTITY_REGEX = Regex(
        """^(.+?)\s*[xX*×]\s*(\d{1,3})$"""
    )

    private val TRAILING_TYPE_REGEX = Regex(
        """(?:\s*[,:\-|·/]+\s*|\s+)(?:debit|credit|debited|credited|dr\.?|cr\.?)$""",
        RegexOption.IGNORE_CASE
    )

    private val TRAILING_SEPARATORS = charArrayOf('-', ':', '|', ',', '·', '/')
    private val LEADING_SEPARATORS = charArrayOf('-', ':', '|', ',', '·', '/')

    @Suppress("SpellCheckingInspection")
    private val UNIT_WORDS = setOf(
        "kg", "kgs", "g", "gm", "gms", "gram", "grams",
        "l", "lt", "ltr", "ltrs", "liter", "liters", "litre", "litres", "ml",
        "km", "kms", "m", "cm", "mm",
        "hr", "hrs", "hour", "hours", "min", "mins", "minute", "minutes",
        "day", "days", "week", "weeks", "month", "months", "year", "years",
        "gb", "mb", "tb", "kbps", "mbps",
        "pc", "pcs", "piece", "pieces", "pack", "packs", "pkt", "box", "boxes",
        "unit", "units", "nos", "rs", "inr", "usd", "eur", "gbp", "mg", "mcg",
        "sqft", "sq", "inch", "inches", "ft", "feet", "dozen", "pair", "pairs",
        "plate", "plates", "cup", "cups", "bottle", "bottles", "can", "cans"
    )

    data class ParsedItem(
        val name: String,
        val quantity: Int
    )

    fun extractQuantityAndName(raw: String): ParsedItem {
        val cleaned = clean(raw)
        if (cleaned.isEmpty()) return ParsedItem(name = cleaned, quantity = 1)

        val trailingMatch = TRAILING_QUANTITY_REGEX.find(cleaned)
        if (trailingMatch != null) {
            val name = trailingMatch.groupValues[1].trimEnd(*TRAILING_SEPARATORS).trim()
            val qty = trailingMatch.groupValues[2].toIntOrNull()
            if (name.isNotEmpty() && qty != null && qty in 1..999) {
                return ParsedItem(name = name, quantity = qty)
            }
        }

        val leadingMatch = LEADING_COMPACT_MULTIPLIER_REGEX.find(cleaned)
            ?: LEADING_QUANTITY_REGEX.find(cleaned)
        if (leadingMatch != null) {
            val qty = leadingMatch.groupValues[1].toIntOrNull()
            val multiplier = leadingMatch.groupValues[2]
            val remainder = leadingMatch.groupValues[3].trimStart(*LEADING_SEPARATORS).trim()
            val firstNextToken = remainder.substringBefore(' ').lowercase()
            val hasExplicitMultiplier = multiplier.isNotEmpty()
            val startsWithDigit = remainder.firstOrNull()?.isDigit() == true
            val isUnitPhrase = !hasExplicitMultiplier && firstNextToken in UNIT_WORDS
            if (remainder.isNotEmpty() &&
                qty != null &&
                qty in 1..999 &&
                !startsWithDigit &&
                !isUnitPhrase
            ) {
                return ParsedItem(name = remainder, quantity = qty)
            }
        }

        return ParsedItem(name = cleaned, quantity = 1)
    }

    fun clean(raw: String): String {
        val original = raw.replace('\u00A0', ' ')
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        if (original.isEmpty()) return original

        var current = original
        var strippedWeekday = false

        stripIfRemaining(current, EXPLICIT_SERIAL_PREFIX_REGEX)?.let { current = it }

        stripIfRemaining(current, LEADING_WEEKDAY_REGEX)?.let {
            current = it
            strippedWeekday = true
        }

        if (strippedWeekday) {
            stripIfRemaining(current, EXPLICIT_SERIAL_PREFIX_REGEX)?.let { current = it }
            stripIfRemaining(current, DELIMITED_LEADING_SERIAL_REGEX)?.let { current = it }
            stripLeadingNumberAfterWeekday(current)?.let { current = it }
        } else {
            stripIfRemaining(current, DELIMITED_LEADING_SERIAL_REGEX)?.let { current = it }
            stripIfRemaining(current, DOUBLE_LEADING_NUMBER_REGEX)?.let { current = it }
        }

        var prev: String
        do {
            prev = current
            val trimmed = current.trimEnd(*TRAILING_SEPARATORS).trim()
            val match = TRAILING_TYPE_REGEX.find(trimmed)
            if (match != null) {
                val candidate = trimmed.substring(0, match.range.first)
                    .trimEnd(*TRAILING_SEPARATORS)
                    .trim()
                if (candidate.isNotEmpty()) {
                    current = candidate
                }
            }
        } while (current != prev)

        current = current
            .trimStart(*LEADING_SEPARATORS)
            .trimEnd(*TRAILING_SEPARATORS)
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        return current.ifEmpty { original }
    }

    private fun stripIfRemaining(input: String, regex: Regex): String? {
        val match = regex.find(input) ?: return null
        val remainder = input.substring(match.range.last + 1)
            .trimStart(*LEADING_SEPARATORS)
            .trim()
        return remainder.takeIf { it.isNotEmpty() }
    }

    private fun stripLeadingNumberAfterWeekday(input: String): String? {
        val match = NUMBER_AFTER_WEEKDAY_REGEX.find(input) ?: return null
        val numberToken = match.groupValues[1]
        val remainder = match.groupValues[2]
            .trimStart(*LEADING_SEPARATORS)
            .trim()
        if (remainder.isEmpty()) return null

        val firstNextToken = remainder.substringBefore(' ').lowercase()
        if (firstNextToken.all(Char::isDigit)) {
            return remainder
        }
        if (firstNextToken in UNIT_WORDS) {
            return null
        }
        if (numberToken.length >= 2) {
            return remainder
        }
        return null
    }
}
