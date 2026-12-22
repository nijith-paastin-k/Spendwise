package com.example.spendwise.ui.theme

import androidx.annotation.StringRes
import com.example.spendwise.R
import com.example.spendwise.domain.preferences.AppearanceMode

typealias ThemeMode = AppearanceMode

val ThemeMode.labelRes: Int
    @StringRes get() = when (this) {
        ThemeMode.SYSTEM -> R.string.appearance_system
        ThemeMode.LIGHT -> R.string.appearance_light
        ThemeMode.DARK -> R.string.appearance_dark
    }

fun ThemeMode.usesDarkColors(systemIsDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemIsDark
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
