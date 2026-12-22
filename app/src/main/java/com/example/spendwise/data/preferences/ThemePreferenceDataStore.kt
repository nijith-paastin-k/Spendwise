package com.example.spendwise.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.spendwise.domain.preferences.AppearanceMode
import com.example.spendwise.domain.preferences.ThemePreferenceRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.settingsDataStore by preferencesDataStore(name = "settings")

@Singleton
class ThemePreferenceDataStore @Inject constructor(
    @ApplicationContext context: Context
) : ThemePreferenceRepository {
    private val dataStore = context.settingsDataStore

    override val themeMode: Flow<AppearanceMode> = dataStore.data.map { preferences ->
        appearanceModeFromStoredValue(preferences[THEME_MODE_KEY])
    }

    override suspend fun setThemeMode(mode: AppearanceMode) {
        dataStore.edit { preferences -> preferences[THEME_MODE_KEY] = mode.name }
    }

    private companion object {
        val THEME_MODE_KEY = stringPreferencesKey("theme_mode")
    }
}

internal fun appearanceModeFromStoredValue(value: String?): AppearanceMode =
    value?.let { storedMode -> AppearanceMode.entries.firstOrNull { it.name == storedMode } }
        ?: AppearanceMode.SYSTEM
