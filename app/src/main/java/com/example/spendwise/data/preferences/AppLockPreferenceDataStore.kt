package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.spendwise.domain.preferences.AppLockPreferenceRepository
import com.example.spendwise.domain.preferences.AppLockPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class AppLockPreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context,
) : AppLockPreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val appLockPreferences: Flow<AppLockPreferences> = dataStore.data.map { prefs ->
        AppLockPreferences(
            isEnabled = prefs[ENABLED_KEY] ?: false,
            pinHash = prefs[PIN_HASH_KEY]?.takeIf { it.isNotBlank() },
            useBiometric = prefs[USE_BIOMETRIC_KEY] ?: true,
            autoLockTimeoutSeconds = prefs[TIMEOUT_SECONDS_KEY] ?: 0,
        )
    }

    override suspend fun setAppLockPreferences(preferences: AppLockPreferences) {
        dataStore.edit { prefs ->
            prefs[ENABLED_KEY] = preferences.isEnabled
            val hash = preferences.pinHash?.takeIf { it.isNotBlank() }
            if (hash == null) {
                prefs.remove(PIN_HASH_KEY)
            } else {
                prefs[PIN_HASH_KEY] = hash
            }
            prefs[USE_BIOMETRIC_KEY] = preferences.useBiometric
            prefs[TIMEOUT_SECONDS_KEY] = preferences.autoLockTimeoutSeconds.coerceAtLeast(0)
        }
    }

    private companion object {
        val ENABLED_KEY = booleanPreferencesKey("app_lock_enabled")
        val PIN_HASH_KEY = stringPreferencesKey("app_lock_pin_hash")
        val USE_BIOMETRIC_KEY = booleanPreferencesKey("app_lock_use_biometric")
        val TIMEOUT_SECONDS_KEY = intPreferencesKey("app_lock_timeout_seconds")
    }
}
