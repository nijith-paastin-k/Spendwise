package com.example.spendwise.ui.notifications

import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.preferences.NotificationCategory

data class NotificationsUiState(
    val selectedCategory: NotificationCategory = NotificationCategory.INBOX,
    val messages: List<NotificationMessage> = emptyList(),
    val isRefreshingReminders: Boolean = false,
) {
    val visibleMessages: List<NotificationMessage>
        get() = messages.filter { it.category == selectedCategory }

    val unreadCount: Int
        get() = messages.count { !it.isRead && it.category != NotificationCategory.TRASH }

    fun countFor(category: NotificationCategory): Int =
        messages.count { it.category == category }

    fun unreadCountFor(category: NotificationCategory): Int =
        messages.count { !it.isRead && it.category == category }
}

sealed interface NotificationsIntent {
    data class CategorySelected(val category: NotificationCategory) : NotificationsIntent
    data class MessageOpened(val id: String) : NotificationsIntent
    data object MarkAllRead : NotificationsIntent
    data class MoveToTrash(val id: String) : NotificationsIntent
    data class RestoreToInbox(val id: String) : NotificationsIntent
    data class DeletePermanently(val id: String) : NotificationsIntent
    data object ClearSelectedCategory : NotificationsIntent
    data object RefreshReminders : NotificationsIntent
}
