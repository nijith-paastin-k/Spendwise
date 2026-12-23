package com.example.finvault

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.finvault.presentation.utils.ThemePreferenceDataStore
import com.example.finvault.domain.model.AppearanceMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThemePreferencePersistenceTest {
    @Test
    fun savedAppearanceCanBeRestoredFromANewRepositoryInstance() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = ThemePreferenceDataStore(context)
        val originalMode = repository.themeMode.first()

        try {
            AppearanceMode.entries.forEach { mode ->
                repository.setThemeMode(mode)
                val restoredMode = ThemePreferenceDataStore(context).themeMode.first()
                assertEquals(mode, restoredMode)
            }
        } finally {
            repository.setThemeMode(originalMode)
        }
    }
}
