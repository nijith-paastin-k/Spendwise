package com.example.spendwise.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.spendwise.R

@Composable
fun SpendwiseTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit
) {
    val darkTheme = mode.usesDarkColors(isSystemInDarkTheme())
    val lightScheme = lightColorScheme(
        primary = colorResource(R.color.brand_light),
        onPrimary = colorResource(R.color.white),
        primaryContainer = colorResource(R.color.brand_container_light),
        onPrimaryContainer = colorResource(R.color.on_brand_container_light),
        secondary = colorResource(R.color.secondary_light),
        onSecondary = colorResource(R.color.white),
        tertiary = colorResource(R.color.income_light),
        onTertiary = colorResource(R.color.white),
        error = colorResource(R.color.expense_light),
        onError = colorResource(R.color.white),
        background = colorResource(R.color.background_light),
        onBackground = colorResource(R.color.text_light),
        surface = colorResource(R.color.surface_light),
        onSurface = colorResource(R.color.text_light),
        surfaceVariant = colorResource(R.color.surface_variant_light),
        onSurfaceVariant = colorResource(R.color.secondary_light),
        outline = colorResource(R.color.border_light),
        outlineVariant = colorResource(R.color.outline_variant_light),
        scrim = colorResource(R.color.scrim_light)
    )
    val darkScheme = darkColorScheme(
        primary = colorResource(R.color.brand_dark),
        onPrimary = colorResource(R.color.on_dark_primary),
        primaryContainer = colorResource(R.color.brand_container_dark),
        onPrimaryContainer = colorResource(R.color.on_brand_container_dark),
        secondary = colorResource(R.color.secondary_dark),
        onSecondary = colorResource(R.color.on_dark_secondary),
        tertiary = colorResource(R.color.income_dark),
        onTertiary = colorResource(R.color.on_dark_income),
        error = colorResource(R.color.expense_dark),
        onError = colorResource(R.color.on_dark_error),
        background = colorResource(R.color.background_dark),
        onBackground = colorResource(R.color.text_dark),
        surface = colorResource(R.color.surface_dark),
        onSurface = colorResource(R.color.text_dark),
        surfaceVariant = colorResource(R.color.surface_variant_dark),
        onSurfaceVariant = colorResource(R.color.secondary_dark),
        outline = colorResource(R.color.border_dark),
        outlineVariant = colorResource(R.color.outline_variant_dark),
        scrim = colorResource(R.color.scrim_dark)
    )
    val context = LocalContext.current
    val view = LocalView.current
    SideEffect {
        val activity = context as? Activity
        if (activity != null) {
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    MaterialTheme(
        colorScheme = if (darkTheme) darkScheme else lightScheme,
        typography = SpendwiseTypography,
        content = content
    )
}
