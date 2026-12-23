package com.example.finvault.domain.usecase

import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.BudgetAlertLevel
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.BudgetStatus
import com.example.finvault.presentation.utils.CurrencyFormatter
import com.example.finvault.presentation.utils.CurrencyPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.ImportedTransactionType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.repository.ThemePreferenceRepository
import java.math.BigDecimal
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.inject.Inject

// --- SetThemeMode ---

class SetThemeMode @Inject constructor(
    private val repository: ThemePreferenceRepository
) {
    suspend operator fun invoke(mode: AppearanceMode) = repository.setThemeMode(mode)
}

// --- ObserveThemeMode ---

class ObserveThemeMode @Inject constructor(
    private val repository: ThemePreferenceRepository
) {
    operator fun invoke() = repository.themeMode
}

// --- BudgetAlertEvaluator ---

data class BudgetCycleWindow(
    val cycleKey: String,
    val startDate: String,
    val endDate: String,
    val totalDays: Int,
    val daysElapsed: Int,
    val daysRemaining: Int,
)

object BudgetAlertEvaluator {
    fun computeCycleWindow(
        asOfDate: String,
        cycleStartDay: Int,
    ): BudgetCycleWindow {
        val safeStartDay = cycleStartDay.coerceIn(
            BudgetPreferences.MIN_CYCLE_DAY,
            BudgetPreferences.MAX_CYCLE_DAY,
        )
        val utc = TimeZone.getTimeZone("UTC")
        val formatter = SimpleDateFormat(DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = utc
        }
        val parsed = formatter.parse(asOfDate, ParsePosition(0))
        val today = Calendar.getInstance(utc, Locale.ROOT).apply {
            if (parsed != null) time = parsed
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val start = Calendar.getInstance(utc, Locale.ROOT).apply {
            timeInMillis = today.timeInMillis
            if (get(Calendar.DAY_OF_MONTH) < safeStartDay) {
                add(Calendar.MONTH, -1)
            }
            set(Calendar.DAY_OF_MONTH, safeStartDay.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        val end = Calendar.getInstance(utc, Locale.ROOT).apply {
            timeInMillis = start.timeInMillis
            add(Calendar.MONTH, 1)
            add(Calendar.DAY_OF_MONTH, -1)
        }
        val totalDays = (TimeUnit.MILLISECONDS.toDays(end.timeInMillis - start.timeInMillis).toInt() + 1)
            .coerceAtLeast(1)
        val elapsed = (TimeUnit.MILLISECONDS.toDays(today.timeInMillis - start.timeInMillis).toInt() + 1)
            .coerceIn(1, totalDays)
        val remaining = (totalDays - elapsed + 1).coerceAtLeast(1)
        val startIso = formatter.format(start.time)
        val endIso = formatter.format(end.time)
        return BudgetCycleWindow(
            cycleKey = "${startIso}_${endIso}",
            startDate = startIso,
            endDate = endIso,
            totalDays = totalDays,
            daysElapsed = elapsed,
            daysRemaining = remaining,
        )
    }

    fun generateThresholdAlerts(
        transactions: List<ImportedTransaction>,
        budgetPreferences: BudgetPreferences,
        asOfDate: String,
        currencyPreferences: CurrencyPreferences,
        nowMillis: Long,
    ): List<NotificationMessage> {
        if (!budgetPreferences.hasAnyBudget || transactions.isEmpty()) return emptyList()
        val window = computeCycleWindow(asOfDate, budgetPreferences.normalizedCycleStartDay)
        val cycleDebits = transactions.filter { tx ->
            tx.type == ImportedTransactionType.DEBIT &&
                tx.date >= window.startDate &&
                tx.date <= window.endDate
        }
        if (cycleDebits.isEmpty()) return emptyList()
        val totalSpent = cycleDebits.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount }
        val spentByCategory = cycleDebits
            .groupBy { TransactionCategorizer.categorize(it).lowercase(Locale.ROOT) }
            .mapValues { entry -> entry.value.fold(BigDecimal.ZERO) { acc, tx -> acc + tx.amount } }

        val alerts = mutableListOf<NotificationMessage>()
        budgetPreferences.monthlyOverallBudget?.takeIf { it > BigDecimal.ZERO }?.let { limit ->
            val status = BudgetPreferences.evaluate("Overall monthly budget", totalSpent, limit)
            buildAlertIfNeeded(status, window.cycleKey, currencyPreferences, nowMillis)?.let(alerts::add)
        }
        budgetPreferences.categoryBudgets.forEach { [category, limit] ->
            if (limit > BigDecimal.ZERO) {
                val spent = spentByCategory[category.lowercase(Locale.ROOT)] ?: BigDecimal.ZERO
                val status = BudgetPreferences.evaluate(category, spent, limit)
                buildAlertIfNeeded(status, window.cycleKey, currencyPreferences, nowMillis)?.let(alerts::add)
            }
        }
        return alerts
    }

    private fun buildAlertIfNeeded(
        status: BudgetStatus,
        cycleKey: String,
        currencyPreferences: CurrencyPreferences,
        nowMillis: Long,
    ): NotificationMessage? {
        val threshold = when (status.alertLevel) {
            BudgetAlertLevel.EXCEEDED_100 -> 100
            BudgetAlertLevel.WARNING_80 -> 80
            BudgetAlertLevel.NORMAL -> return null
        }
        val slug = status.label.lowercase(Locale.ROOT).replace(NON_ALNUM_REGEX, "_")
        val spentFormatted = CurrencyFormatter.format(status.spent, currencyPreferences)
        val limitFormatted = CurrencyFormatter.format(status.limit, currencyPreferences)
        val title = if (threshold == 100) {
            "Budget exceeded: ${status.label}"
        } else {
            "Budget warning (80%): ${status.label}"
        }
        val body = "${status.percentUsed}% used ($spentFormatted of $limitFormatted) in current cycle."
        return NotificationMessage(
            id = "budget_alert_${cycleKey}_${slug}_$threshold",
            title = title,
            body = body,
            category = NotificationCategory.INBOX,
            timestampMillis = nowMillis,
        )
    }

    private const val DATE_PATTERN = "yyyy-MM-dd"
    private val NON_ALNUM_REGEX = Regex("""[^a-z0-9]+""")
}
