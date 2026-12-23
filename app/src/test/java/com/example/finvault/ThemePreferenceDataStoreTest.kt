package com.example.finvault

import com.example.finvault.presentation.utils.appearanceModeFromStoredValue
import com.example.finvault.domain.model.AppearanceMode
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
