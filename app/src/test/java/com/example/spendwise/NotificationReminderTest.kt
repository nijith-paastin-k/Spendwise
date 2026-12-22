package com.example.spendwise

import com.example.spendwise.domain.emi.EmiPlan
import com.example.spendwise.domain.notifications.EmiReminderGenerator
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.preferences.CurrencyPreferences
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.ui.notifications.NotificationsUiState
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationReminderTest {

    @Test
    fun generatesOverdueDueTodayAndUpcomingRemindersAndSkipsFarOrCompleted() {
        val plans = listOf(
            samplePlan(id = "overdue", name = "Car Loan", nextDueDate = "2026-12-19"),
            samplePlan(id = "today", name = "Home Loan", nextDueDate = "2026-12-21"),
            samplePlan(id = "upcoming", name = "Phone EMI", nextDueDate = "2026-12-25"),
            samplePlan(id = "far", name = "Laptop EMI", nextDueDate = "2027-01-10"),
            samplePlan(
                id = "done",
                name = "Bike Loan",
                nextDueDate = "2026-12-21",
                paidInstallments = 12,
                totalInstallments = 12,
            ),
        )

        val generated = EmiReminderGenerator.generate(
            plans = plans,
            asOfDate = "2026-12-21",
            currencyPreferences = CurrencyPreferences.DEFAULT,
            nowMillis = 1_797_850_000_000L,
        )

        assertEquals(3, generated.size)
        val byId = generated.associateBy { it.id }

        val overdue = byId["emi_overdue_overdue_2026-12-19"]!!
        assertEquals(NotificationCategory.INBOX, overdue.category)
        assertTrue(overdue.body.contains("19-December-2026 Saturday"))

        val today = byId["emi_due_today_today_2026-12-21"]!!
        assertEquals(NotificationCategory.INBOX, today.category)
        assertTrue(today.body.contains("21-December-2026 Monday"))

        val upcoming = byId["emi_upcoming_upcoming_2026-12-25"]!!
        assertEquals(NotificationCategory.SCHEDULED, upcoming.category)
        assertTrue(upcoming.body.contains("4 days"))
        assertTrue(upcoming.body.contains("25-December-2026 Friday"))
    }

    @Test
    fun notificationsUiStateFiltersByFolderAndExcludesTrashFromUnreadCount() {
        val state = NotificationsUiState(
            selectedCategory = NotificationCategory.INBOX,
            messages = listOf(
                NotificationMessage("1", "Inbox 1", "Body", NotificationCategory.INBOX, 10L, isRead = false),
                NotificationMessage("2", "Inbox 2", "Body", NotificationCategory.INBOX, 20L, isRead = true),
                NotificationMessage("3", "Scheduled 1", "Body", NotificationCategory.SCHEDULED, 30L, isRead = false),
                NotificationMessage("4", "Trash 1", "Body", NotificationCategory.TRASH, 40L, isRead = false),
            ),
        )

        assertEquals(2, state.visibleMessages.size)
        assertEquals(2, state.unreadCount)
        assertEquals(1, state.unreadCountFor(NotificationCategory.INBOX))
        assertEquals(1, state.countFor(NotificationCategory.TRASH))
    }

    private fun samplePlan(
        id: String,
        name: String,
        nextDueDate: String,
        paidInstallments: Int = 2,
        totalInstallments: Int = 12,
    ): EmiPlan = EmiPlan(
        id = id,
        name = name,
        lender = "",
        monthlyAmount = BigDecimal("5000.00"),
        totalInstallments = totalInstallments,
        paidInstallments = paidInstallments,
        nextDueDate = nextDueDate,
        totalLoanAmount = BigDecimal("60000.00"),
        currentOutstanding = BigDecimal("50000.00"),
        startedDate = "2026-10-21",
        notes = "",
    )
}
