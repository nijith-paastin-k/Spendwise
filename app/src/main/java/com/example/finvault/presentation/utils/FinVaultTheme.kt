package com.example.finvault.presentation.utils

import android.app.Activity
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.example.finvault.R
import com.example.finvault.domain.model.AppearanceMode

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

@Composable
fun FinVaultTheme(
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
        typography = FinVaultTypography,
        content = content
    )
}

object FinVaultFontFamilies {
    val default: FontFamily = FontFamily.SansSerif
}

object FinVaultFontSizes {
    val micro = 11.sp
    val small = 12.sp
    val medium = 14.sp
    val large = 16.sp
    val titleLarge = 20.sp
    val headlineSmall = 26.sp
    val headlineMedium = 28.sp
    val headlineLarge = 32.sp
    val displaySmall = 38.sp
    val displayMedium = 44.sp
    val displayLarge = 52.sp
}

object FinVaultLineHeights {
    val micro = 14.sp
    val small = 16.sp
    val medium = 20.sp
    val large = 22.sp
    val bodyLarge = 24.sp
    val titleLarge = 26.sp
    val headlineSmall = 32.sp
    val headlineMedium = 34.sp
    val headlineLarge = 38.sp
    val displaySmall = 44.sp
    val displayMedium = 50.sp
    val displayLarge = 58.sp
}

object FinVaultLetterSpacing {
    val displayLarge = (-1.5).sp
    val displayMedium = (-1.35).sp
    val displaySmall = (-1.25).sp
    val headlineLarge = (-0.75).sp
    val headlineMedium = (-0.6).sp
    val headlineSmall = (-0.5).sp
    val titleLarge = (-0.25).sp
    val titleMedium = (-0.1).sp
    val titleSmall = 0.sp
    val labelMedium = 0.15.sp
    val labelMicro = 0.3.sp
}

object FinVaultFontWeights {
    val regular: FontWeight = FontWeight.Normal
    val medium: FontWeight = FontWeight.Medium
    val semiBold: FontWeight = FontWeight.SemiBold
    val bold: FontWeight = FontWeight.Bold
}

const val TABULAR_NUMERALS_FEATURE = "tnum"

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMERALS_FEATURE)

val FinVaultTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.bold,
        fontSize = FinVaultFontSizes.displayLarge,
        lineHeight = FinVaultLineHeights.displayLarge,
        letterSpacing = FinVaultLetterSpacing.displayLarge,
        fontFeatureSettings = TABULAR_NUMERALS_FEATURE
    ),
    displayMedium = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.bold,
        fontSize = FinVaultFontSizes.displayMedium,
        lineHeight = FinVaultLineHeights.displayMedium,
        letterSpacing = FinVaultLetterSpacing.displayMedium,
        fontFeatureSettings = TABULAR_NUMERALS_FEATURE
    ),
    displaySmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.bold,
        fontSize = FinVaultFontSizes.displaySmall,
        lineHeight = FinVaultLineHeights.displaySmall,
        letterSpacing = FinVaultLetterSpacing.displaySmall,
        fontFeatureSettings = TABULAR_NUMERALS_FEATURE
    ),
    headlineLarge = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.bold,
        fontSize = FinVaultFontSizes.headlineLarge,
        lineHeight = FinVaultLineHeights.headlineLarge,
        letterSpacing = FinVaultLetterSpacing.headlineLarge
    ),
    headlineMedium = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.headlineMedium,
        lineHeight = FinVaultLineHeights.headlineMedium,
        letterSpacing = FinVaultLetterSpacing.headlineMedium
    ),
    headlineSmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.headlineSmall,
        lineHeight = FinVaultLineHeights.headlineSmall,
        letterSpacing = FinVaultLetterSpacing.headlineSmall
    ),
    titleLarge = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.titleLarge,
        lineHeight = FinVaultLineHeights.titleLarge,
        letterSpacing = FinVaultLetterSpacing.titleLarge
    ),
    titleMedium = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.large,
        lineHeight = FinVaultLineHeights.large,
        letterSpacing = FinVaultLetterSpacing.titleMedium
    ),
    titleSmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.medium,
        lineHeight = FinVaultLineHeights.medium,
        letterSpacing = FinVaultLetterSpacing.titleSmall
    ),
    bodyLarge = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.regular,
        fontSize = FinVaultFontSizes.large,
        lineHeight = FinVaultLineHeights.bodyLarge
    ),
    bodyMedium = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.regular,
        fontSize = FinVaultFontSizes.medium,
        lineHeight = FinVaultLineHeights.medium
    ),
    bodySmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.regular,
        fontSize = FinVaultFontSizes.small,
        lineHeight = FinVaultLineHeights.small
    ),
    labelLarge = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.semiBold,
        fontSize = FinVaultFontSizes.medium,
        lineHeight = FinVaultLineHeights.medium
    ),
    labelMedium = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.medium,
        fontSize = FinVaultFontSizes.small,
        lineHeight = FinVaultLineHeights.small,
        letterSpacing = FinVaultLetterSpacing.labelMedium
    ),
    labelSmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.medium,
        fontSize = FinVaultFontSizes.micro,
        lineHeight = FinVaultLineHeights.micro,
        letterSpacing = FinVaultLetterSpacing.labelMicro
    )
)

object FinVaultDimensions {
    val hairline = 1.dp
    val strokeWidth = 2.dp
    val xsDot = 8.dp
    val radioDot = 9.dp
    val iconXxs = 14.dp
    val iconSm = 16.dp
    val iconMd = 18.dp
    val iconLg = 19.dp
    val icon = 24.dp
    val sectionIconBadge = 28.dp
    val avatar = 42.dp
    val avatarLg = 56.dp
    val brandLogo = 64.dp
    val splashLogo = 76.dp
    val touchTarget = 48.dp
    val chipHeight = 38.dp
    val segmentedItemHeight = 44.dp
    val radioCardMinHeight = 46.dp
    val buttonHeight = 48.dp
    val authSecondaryButtonHeight = 50.dp
    val authPrimaryButtonHeight = 52.dp
    val rowCompact = 60.dp
    val row = 72.dp
    val rowIconCompact = 40.dp
    val rowIcon = 44.dp
    val progressHeight = 5.dp
    val badgeRadius = 8.dp
    val compactRadius = 12.dp
    val inputRadius = 14.dp
    val cardRadius = 18.dp
    val brandLogoRadius = 20.dp
    val heroRadius = 22.dp
    val splashLogoRadius = 24.dp
    val navRadius = 28.dp
    val navIconSelected = 38.dp
    val navIconUnselected = 34.dp
    val navElevation = 8.dp
    val eyeStroke = 1.8.dp
    val summaryStackBreakpoint = 360.dp
    val dialogListMaxHeight = 360.dp
    val drawerWidth = 304.dp
}

object FinVaultSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val screen = 20.dp
}

object FinVaultShapes {
    val badge = RoundedCornerShape(FinVaultDimensions.badgeRadius)
    val compact = RoundedCornerShape(FinVaultDimensions.compactRadius)
    val input = RoundedCornerShape(FinVaultDimensions.inputRadius)
    val card = RoundedCornerShape(FinVaultDimensions.cardRadius)
    val brandLogo = RoundedCornerShape(FinVaultDimensions.brandLogoRadius)
    val hero = RoundedCornerShape(FinVaultDimensions.heroRadius)
    val splashLogo = RoundedCornerShape(FinVaultDimensions.splashLogoRadius)
    val navigation = RoundedCornerShape(FinVaultDimensions.navRadius)
}

object FinVaultGlassDefaults {
    const val DARK_BACKGROUND_LUMINANCE_THRESHOLD = 0.5f
    const val CARD_DARK_TOP_ALPHA = 0.68f
    const val CARD_DARK_BOTTOM_ALPHA = 0.44f
    const val CARD_LIGHT_TOP_ALPHA = 0.84f
    const val CARD_LIGHT_BOTTOM_ALPHA = 0.64f
    const val BORDER_DARK_HIGHLIGHT_ALPHA = 0.28f
    const val BORDER_DARK_MID_ALPHA = 0.12f
    const val BORDER_DARK_EDGE_ALPHA = 0.05f
    const val BORDER_LIGHT_HIGHLIGHT_ALPHA = 0.92f
    const val BORDER_LIGHT_MID_ALPHA = 0.36f
    const val BORDER_LIGHT_EDGE_ALPHA = 0.16f
    const val SHEEN_DARK_ALPHA = 0.08f
    const val SHEEN_LIGHT_ALPHA = 0.28f
    const val DRAWER_DARK_ALPHA = 0.90f
    const val DRAWER_LIGHT_ALPHA = 0.92f
    const val BANNER_DARK_ALPHA = 0.56f
    const val BANNER_LIGHT_ALPHA = 0.68f
    const val HERO_DARK_TOP_ALPHA = 0.88f
    const val HERO_DARK_BOTTOM_ALPHA = 0.64f
    const val HERO_LIGHT_TOP_ALPHA = 0.96f
    const val HERO_LIGHT_BOTTOM_ALPHA = 0.86f
    const val ORB_DARK_PRIMARY_ALPHA = 0.34f
    const val ORB_DARK_INFO_ALPHA = 0.24f
    const val ORB_DARK_INCOME_ALPHA = 0.14f
    const val ORB_LIGHT_PRIMARY_ALPHA = 0.46f
    const val ORB_LIGHT_INFO_ALPHA = 0.22f
    const val ORB_LIGHT_INCOME_ALPHA = 0.14f
}

object FinVaultGlyphs {
    val analysis: ImageVector by lazy {
        Builder(
            name = "Analysis",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(4f, 19f)
            lineTo(4f, 12f)
            lineTo(8f, 12f)
            lineTo(8f, 19f)
            close()
            moveTo(10f, 19f)
            lineTo(10f, 5f)
            lineTo(14f, 5f)
            lineTo(14f, 19f)
            close()
            moveTo(16f, 19f)
            lineTo(16f, 9f)
            lineTo(20f, 9f)
            lineTo(20f, 19f)
            close()
        }.build()
    }

    val errorCircle: ImageVector by lazy {
        Builder(
            name = "ErrorCircle",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveTo(6.48f, 22f, 12f, 22f)
            reflectiveCurveTo(22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f)
            close()
            moveTo(13f, 13f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            horizontalLineTo(13f)
            verticalLineTo(13f)
            close()
            moveTo(13f, 17f)
            horizontalLineTo(11f)
            verticalLineTo(15f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            close()
        }.build()
    }

    val fileDoc: ImageVector by lazy {
        Builder(
            name = "FileDoc",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(14f, 2f)
            horizontalLineTo(6f)
            curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
            verticalLineTo(20f)
            curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
            horizontalLineTo(18f)
            curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
            verticalLineTo(8f)
            close()
            moveTo(13f, 9f)
            verticalLineTo(3.5f)
            lineTo(18.5f, 9f)
            close()
            moveTo(8f, 13f)
            horizontalLineTo(16f)
            verticalLineTo(14.6f)
            horizontalLineTo(8f)
            close()
            moveTo(8f, 16.5f)
            horizontalLineTo(13.5f)
            verticalLineTo(18.1f)
            horizontalLineTo(8f)
            close()
        }.build()
    }

    val cloud: ImageVector by lazy {
        Builder(
            name = "Cloud",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
            curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f)
            curveTo(0f, 17.31f, 2.69f, 20f, 6f, 20f)
            horizontalLineTo(19f)
            curveTo(21.76f, 20f, 24f, 17.76f, 24f, 15f)
            curveTo(24f, 12.36f, 21.95f, 10.22f, 19.35f, 10.04f)
            close()
        }.build()
    }

    val link: ImageVector by lazy {
        Builder(
            name = "Link",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(3.9f, 12f)
            curveTo(3.9f, 10.29f, 5.29f, 8.9f, 7f, 8.9f)
            horizontalLineTo(11f)
            verticalLineTo(7f)
            horizontalLineTo(7f)
            curveTo(4.24f, 7f, 2f, 9.24f, 2f, 12f)
            reflectiveCurveTo(4.24f, 17f, 7f, 17f)
            horizontalLineTo(11f)
            verticalLineTo(15.1f)
            horizontalLineTo(7f)
            curveTo(5.29f, 15.1f, 3.9f, 13.71f, 3.9f, 12f)
            close()
            moveTo(8f, 13f)
            horizontalLineTo(16f)
            verticalLineTo(11f)
            horizontalLineTo(8f)
            close()
            moveTo(17f, 7f)
            horizontalLineTo(13f)
            verticalLineTo(8.9f)
            horizontalLineTo(17f)
            curveTo(18.71f, 8.9f, 20.1f, 10.29f, 20.1f, 12f)
            reflectiveCurveTo(18.71f, 15.1f, 17f, 15.1f)
            horizontalLineTo(13f)
            verticalLineTo(17f)
            horizontalLineTo(17f)
            curveTo(19.76f, 17f, 22f, 14.76f, 22f, 12f)
            reflectiveCurveTo(19.76f, 7f, 17f, 7f)
            close()
        }.build()
    }

    val shieldLock: ImageVector by lazy {
        Builder(
            name = "ShieldLock",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            lineTo(4f, 5.5f)
            verticalLineTo(11.1f)
            curveTo(4f, 16.2f, 7.41f, 20.89f, 12f, 22f)
            curveTo(16.59f, 20.89f, 20f, 16.2f, 20f, 11.1f)
            verticalLineTo(5.5f)
            close()
            moveTo(12f, 8.2f)
            curveTo(13.2f, 8.2f, 14.2f, 9.2f, 14.2f, 10.4f)
            verticalLineTo(11.5f)
            horizontalLineTo(14.8f)
            curveTo(15.2f, 11.5f, 15.5f, 11.8f, 15.5f, 12.2f)
            verticalLineTo(15.6f)
            curveTo(15.5f, 16f, 15.2f, 16.3f, 14.8f, 16.3f)
            horizontalLineTo(9.2f)
            curveTo(8.8f, 16.3f, 8.5f, 16f, 8.5f, 15.6f)
            verticalLineTo(12.2f)
            curveTo(8.5f, 11.8f, 8.8f, 11.5f, 9.2f, 11.5f)
            horizontalLineTo(9.8f)
            verticalLineTo(10.4f)
            curveTo(9.8f, 9.2f, 10.8f, 8.2f, 12f, 8.2f)
            close()
            moveTo(12f, 9.7f)
            curveTo(11.6f, 9.7f, 11.3f, 10f, 11.3f, 10.4f)
            verticalLineTo(11.5f)
            horizontalLineTo(12.7f)
            verticalLineTo(10.4f)
            curveTo(12.7f, 10f, 12.4f, 9.7f, 12f, 9.7f)
            close()
        }.build()
    }

    val copy: ImageVector by lazy {
        Builder(
            name = "Copy",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(16f, 1f)
            horizontalLineTo(4f)
            curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f)
            verticalLineTo(17f)
            horizontalLineTo(4f)
            verticalLineTo(3f)
            horizontalLineTo(16f)
            close()
            moveTo(19f, 5f)
            horizontalLineTo(8f)
            curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f)
            verticalLineTo(21f)
            curveTo(6f, 22.1f, 6.9f, 23f, 8f, 23f)
            horizontalLineTo(19f)
            curveTo(20.1f, 23f, 21f, 22.1f, 21f, 21f)
            verticalLineTo(7f)
            curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f)
            close()
            moveTo(19f, 21f)
            horizontalLineTo(8f)
            verticalLineTo(7f)
            horizontalLineTo(19f)
            close()
        }.build()
    }

    val car: ImageVector by lazy {
        Builder(
            name = "Car",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f)
            horizontalLineTo(6.5f)
            curveTo(5.84f, 5f, 5.29f, 5.42f, 5.08f, 6.01f)
            lineTo(3f, 12f)
            verticalLineTo(20f)
            curveTo(3f, 20.55f, 3.45f, 21f, 4f, 21f)
            horizontalLineTo(5f)
            curveTo(5.55f, 21f, 6f, 20.55f, 6f, 20f)
            verticalLineTo(19f)
            horizontalLineTo(18f)
            verticalLineTo(20f)
            curveTo(18f, 20.55f, 18.45f, 21f, 19f, 21f)
            horizontalLineTo(20f)
            curveTo(20.55f, 21f, 21f, 20.55f, 21f, 20f)
            verticalLineTo(12f)
            close()
            moveTo(6.5f, 16f)
            curveTo(5.67f, 16f, 5f, 15.33f, 5f, 14.5f)
            reflectiveCurveTo(5.67f, 13f, 6.5f, 13f)
            reflectiveCurveTo(8f, 13.67f, 8f, 14.5f)
            reflectiveCurveTo(7.33f, 16f, 6.5f, 16f)
            close()
            moveTo(17.5f, 16f)
            curveTo(16.67f, 16f, 16f, 15.33f, 16f, 14.5f)
            reflectiveCurveTo(16.67f, 13f, 17.5f, 13f)
            reflectiveCurveTo(19f, 13.67f, 19f, 14.5f)
            reflectiveCurveTo(18.33f, 16f, 17.5f, 16f)
            close()
            moveTo(5f, 11f)
            lineTo(6.5f, 6.5f)
            horizontalLineTo(17.5f)
            lineTo(19f, 11f)
            close()
        }.build()
    }

    val bank: ImageVector by lazy {
        Builder(
            name = "Bank",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 2f)
            lineTo(2f, 7f)
            verticalLineTo(9f)
            horizontalLineTo(22f)
            verticalLineTo(7f)
            close()
            moveTo(4f, 11f)
            verticalLineTo(17f)
            horizontalLineTo(7f)
            verticalLineTo(11f)
            close()
            moveTo(10.5f, 11f)
            verticalLineTo(17f)
            horizontalLineTo(13.5f)
            verticalLineTo(11f)
            close()
            moveTo(17f, 11f)
            verticalLineTo(17f)
            horizontalLineTo(20f)
            verticalLineTo(11f)
            close()
            moveTo(2f, 19f)
            verticalLineTo(21f)
            horizontalLineTo(22f)
            verticalLineTo(19f)
            close()
        }.build()
    }
}
