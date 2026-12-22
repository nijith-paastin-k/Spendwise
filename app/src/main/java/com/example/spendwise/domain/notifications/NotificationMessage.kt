package com.example.spendwise.domain.notifications

import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.emi.EmiScheduleCalculations
import com.example.spendwise.domain.preferences.CurrencyFormatter
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NotificationCategory
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow

data class NotificationMessage(
    val id: String,
    val title: String,
    val body: String,
    val category: NotificationCategory,
    val timestampMillis: Long,
    val isRead: Boolean = false,
)

interface NotificationMessageRepository {
    val messages: Flow<List<NotificationMessage>>
    suspend fun addMessage(message: NotificationMessage)
    suspend fun addMessagesIfAbsent(messages: List<NotificationMessage>): List<NotificationMessage>
    suspend fun markAsRead(id: String)
    suspend fun markAllAsRead(category: NotificationCategory? = null)
    suspend fun moveToCategory(id: String, category: NotificationCategory)
    suspend fun deleteMessage(id: String)
    suspend fun clearCategory(category: NotificationCategory)
}

object EmiReminderGenerator {
    private const val UPCOMING_WINDOW_DAYS = 7L
    private const val ISO_DATE_PATTERN = "yyyy-MM-dd"
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    fun generate(
        plans: List<EmiPlan>,
        asOfDate: String,
        currencyPreferences: CurrencyPreferences,
        nowMillis: Long,
    ): List<NotificationMessage> {
        val todayMillis = parseUtcDateMillis(asOfDate) ?: return emptyList()
        return plans
            .filterNot { it.isCompleted }
            .mapNotNull { plan ->
                val dueDate = plan.nextDueDate.trim()
                if (dueDate.isBlank()) return@mapNotNull null
                val dueMillis = parseUtcDateMillis(dueDate) ?: return@mapNotNull null
                val daysUntilDue = TimeUnit.MILLISECONDS.toDays(dueMillis - todayMillis)
                if (daysUntilDue > UPCOMING_WINDOW_DAYS) return@mapNotNull null

                val formattedAmount = CurrencyFormatter.format(plan.monthlyAmount, currencyPreferences)
                val formattedDate = SpendwiseDateFormatter.formatIsoDate(dueDate)

                when {
                    daysUntilDue < 0 -> NotificationMessage(
                        id = "emi_overdue_${plan.id}_$dueDate",
                        title = "EMI Overdue: ${plan.name}",
                        body = "$formattedAmount was due on $formattedDate.",
                        category = NotificationCategory.INBOX,
                        timestampMillis = nowMillis,
                    )

                    daysUntilDue == 0L -> NotificationMessage(
                        id = "emi_due_today_${plan.id}_$dueDate",
                        title = "EMI Due Today: ${plan.name}",
                        body = "$formattedAmount is due today ($formattedDate).",
                        category = NotificationCategory.INBOX,
                        timestampMillis = nowMillis,
                    )

                    else -> NotificationMessage(
                        id = "emi_upcoming_${plan.id}_$dueDate",
                        title = "Upcoming EMI: ${plan.name}",
                        body = "$formattedAmount due in $daysUntilDue day${if (daysUntilDue == 1L) "" else "s"} ($formattedDate).",
                        category = NotificationCategory.SCHEDULED,
                        timestampMillis = nowMillis,
                    )
                }
            }
    }

    fun currentUtcDateString(): String =
        EmiScheduleCalculations.todayIsoDate()

    private fun parseUtcDateMillis(value: String): Long? {
        val parser = SimpleDateFormat(ISO_DATE_PATTERN, Locale.ROOT).apply {
            isLenient = false
            timeZone = UTC
        }
        val position = ParsePosition(0)
        return parser.parse(value, position)?.takeIf { position.index == value.length }?.time
    }
}
