package com.example.spendwise.domain.preferences

import kotlinx.coroutines.flow.Flow

interface ThemePreferenceRepository {
    val themeMode: Flow<AppearanceMode>

    suspend fun setThemeMode(mode: AppearanceMode)
}
