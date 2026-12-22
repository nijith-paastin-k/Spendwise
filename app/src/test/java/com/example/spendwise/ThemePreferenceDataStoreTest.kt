package com.example.spendwise

import com.example.spendwise.data.preferences.appearanceModeFromStoredValue
import com.example.spendwise.domain.preferences.AppearanceMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemePreferenceDataStoreTest {
    @Test
    fun missingOrInvalidStoredPreferenceDefaultsToSystem() {
        assertEquals(AppearanceMode.SYSTEM, appearanceModeFromStoredValue(null))
        assertEquals(AppearanceMode.SYSTEM, appearanceModeFromStoredValue("unknown"))
    }

    @Test
    fun validStoredPreferencesRestoreTheirModes() {
        AppearanceMode.entries.forEach { mode ->
            assertEquals(mode, appearanceModeFromStoredValue(mode.name))
        }
    }
}
