package com.example.spendwise.domain.preferences

import kotlinx.coroutines.flow.Flow

enum class NotificationCategory(val shortCode: String) {
    INBOX(shortCode = "IN"),
    SENT(shortCode = "SE"),
    SPAM(shortCode = "SP"),
    TRASH(shortCode = "TR"),
    DRAFT(shortCode = "DR"),
    SCHEDULED(shortCode = "SC");

    companion object {
        fun fromStored(value: String?): NotificationCategory? =
            entries.firstOrNull { it.name == value }
    }
}

data class NotificationPreferences(
    val enabledCategories: Set<NotificationCategory> = DEFAULT_ENABLED,
) {
    fun toggle(category: NotificationCategory): NotificationPreferences {
        val updated = if (category in enabledCategories) {
            enabledCategories - category
        } else {
            enabledCategories + category
        }
        return copy(enabledCategories = updated)
    }

    companion object {
        val DEFAULT_ENABLED: Set<NotificationCategory> = setOf(
            NotificationCategory.INBOX,
            NotificationCategory.SENT,
            NotificationCategory.DRAFT,
            NotificationCategory.SCHEDULED,
        )
        val DEFAULT = NotificationPreferences()
    }
}

interface NotificationPreferenceRepository {
    val notificationPreferences: Flow<NotificationPreferences>
    suspend fun setNotificationPreferences(preferences: NotificationPreferences)
}
