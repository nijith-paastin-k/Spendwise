package com.example.spendwise

import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.preferences.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferencesTest {
    @Test
    fun defaultEnablesInboxSentDraftAndScheduledOnly() {
        val prefs = NotificationPreferences.DEFAULT
        assertEquals(
            setOf(
                NotificationCategory.INBOX,
                NotificationCategory.SENT,
                NotificationCategory.DRAFT,
                NotificationCategory.SCHEDULED,
            ),
            prefs.enabledCategories,
        )
        assertFalse(NotificationCategory.SPAM in prefs.enabledCategories)
        assertFalse(NotificationCategory.TRASH in prefs.enabledCategories)
    }

    @Test
    fun toggleAddsAndRemovesCategoriesAndAllowsAllOff() {
        val withSpam = NotificationPreferences.DEFAULT.toggle(NotificationCategory.SPAM)
        assertTrue(NotificationCategory.SPAM in withSpam.enabledCategories)

        val muted = NotificationCategory.entries.fold(
            NotificationPreferences(enabledCategories = NotificationCategory.entries.toSet()),
        ) { acc, category ->
            acc.toggle(category)
        }
        assertTrue(muted.enabledCategories.isEmpty())
    }
}
