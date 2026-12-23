package com.example.finvault

import com.example.finvault.presentation.utils.ThemeMode
import com.example.finvault.presentation.utils.usesDarkColors
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {
    @Test
    fun systemModeFollowsTheSystemSetting() {
        assertTrue(ThemeMode.SYSTEM.usesDarkColors(systemIsDark = true))
        assertFalse(ThemeMode.SYSTEM.usesDarkColors(systemIsDark = false))
    }

    @Test
    fun lightAndDarkModesOverrideTheSystemSetting() {
        assertFalse(ThemeMode.LIGHT.usesDarkColors(systemIsDark = true))
        assertFalse(ThemeMode.LIGHT.usesDarkColors(systemIsDark = false))
        assertTrue(ThemeMode.DARK.usesDarkColors(systemIsDark = true))
        assertTrue(ThemeMode.DARK.usesDarkColors(systemIsDark = false))
    }
}
