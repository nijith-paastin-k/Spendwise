package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.example.spendwise.domain.preferences.NotificationCategory
import com.example.spendwise.domain.preferences.NotificationPreferenceRepository
import com.example.spendwise.domain.preferences.NotificationPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class NotificationPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : NotificationPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val notificationPreferences: Flow<NotificationPreferences> =
        dataStore.data.map { prefs ->
            val initialized = prefs[INITIALIZED_KEY] ?: false
            val enabled = if (!initialized) {
                NotificationPreferences.DEFAULT_ENABLED
            } else {
                prefs[ENABLED_CATEGORIES_KEY]
                    ?.mapNotNull(NotificationCategory::fromStored)
                    ?.toSet()
                    .orEmpty()
            }
            NotificationPreferences(enabledCategories = enabled)
        }

    override suspend fun setNotificationPreferences(preferences: NotificationPreferences) {
        dataStore.edit { prefs ->
            prefs[INITIALIZED_KEY] = true
            prefs[ENABLED_CATEGORIES_KEY] = preferences.enabledCategories.map { it.name }.toSet()
        }
    }

    private companion object {
        val INITIALIZED_KEY = booleanPreferencesKey("notification_categories_initialized")
        val ENABLED_CATEGORIES_KEY = stringSetPreferencesKey("notification_categories_enabled")
    }
}
