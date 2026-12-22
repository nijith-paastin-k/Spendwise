package com.example.spendwise.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object SpendwiseFontFamilies {
    val default: FontFamily = FontFamily.SansSerif
}

object SpendwiseFontSizes {
    val micro = 11.sp
    val small = 12.sp
    val medium = 14.sp
    val large = 16.sp
    val titleLarge = 20.sp
    val headlineSmall = 26.sp
    val displaySmall = 38.sp
}

object SpendwiseLineHeights {
    val micro = 14.sp
    val small = 16.sp
    val medium = 20.sp
    val large = 22.sp
    val bodyLarge = 24.sp
    val titleLarge = 26.sp
    val headlineSmall = 32.sp
    val displaySmall = 44.sp
}

object SpendwiseLetterSpacing {
    val displaySmall = (-1.25).sp
    val headlineSmall = (-0.5).sp
    val titleLarge = (-0.25).sp
    val titleMedium = (-0.1).sp
    val labelMicro = 0.25.sp
}

object SpendwiseFontWeights {
    val regular: FontWeight = FontWeight.Normal
    val medium: FontWeight = FontWeight.Medium
    val semiBold: FontWeight = FontWeight.SemiBold
    val bold: FontWeight = FontWeight.Bold
}

const val TABULAR_NUMERALS_FEATURE = "tnum"

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TABULAR_NUMERALS_FEATURE)

val SpendwiseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.bold,
        fontSize = SpendwiseFontSizes.displaySmall,
        lineHeight = SpendwiseLineHeights.displaySmall,
        letterSpacing = SpendwiseLetterSpacing.displaySmall,
        fontFeatureSettings = TABULAR_NUMERALS_FEATURE
    ),
    headlineSmall = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.semiBold,
        fontSize = SpendwiseFontSizes.headlineSmall,
        lineHeight = SpendwiseLineHeights.headlineSmall,
        letterSpacing = SpendwiseLetterSpacing.headlineSmall
    ),
    titleLarge = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.semiBold,
        fontSize = SpendwiseFontSizes.titleLarge,
        lineHeight = SpendwiseLineHeights.titleLarge,
        letterSpacing = SpendwiseLetterSpacing.titleLarge
    ),
    titleMedium = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.semiBold,
        fontSize = SpendwiseFontSizes.large,
        lineHeight = SpendwiseLineHeights.large,
        letterSpacing = SpendwiseLetterSpacing.titleMedium
    ),
    bodyLarge = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.regular,
        fontSize = SpendwiseFontSizes.large,
        lineHeight = SpendwiseLineHeights.bodyLarge
    ),
    bodyMedium = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.regular,
        fontSize = SpendwiseFontSizes.medium,
        lineHeight = SpendwiseLineHeights.medium
    ),
    bodySmall = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.regular,
        fontSize = SpendwiseFontSizes.small,
        lineHeight = SpendwiseLineHeights.small
    ),
    labelLarge = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.semiBold,
        fontSize = SpendwiseFontSizes.medium,
        lineHeight = SpendwiseLineHeights.medium
    ),
    labelMedium = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.medium,
        fontSize = SpendwiseFontSizes.small,
        lineHeight = SpendwiseLineHeights.small
    ),
    labelSmall = TextStyle(
        fontFamily = SpendwiseFontFamilies.default,
        fontWeight = SpendwiseFontWeights.medium,
        fontSize = SpendwiseFontSizes.micro,
        lineHeight = SpendwiseLineHeights.micro,
        letterSpacing = SpendwiseLetterSpacing.labelMicro
    )
)

object SpendwiseDimensions {
    val hairline = 1.dp
    val strokeWidth = 2.dp
    val xsDot = 8.dp
    val radioDot = 9.dp
    val iconXxs = 14.dp
    val iconXs = 15.dp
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
    val providerChipHeight = 42.dp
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

object SpendwiseSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val screen = 20.dp
}

object SpendwiseShapes {
    val badge = RoundedCornerShape(SpendwiseDimensions.badgeRadius)
    val compact = RoundedCornerShape(SpendwiseDimensions.compactRadius)
    val input = RoundedCornerShape(SpendwiseDimensions.inputRadius)
    val card = RoundedCornerShape(SpendwiseDimensions.cardRadius)
    val brandLogo = RoundedCornerShape(SpendwiseDimensions.brandLogoRadius)
    val hero = RoundedCornerShape(SpendwiseDimensions.heroRadius)
    val splashLogo = RoundedCornerShape(SpendwiseDimensions.splashLogoRadius)
    val navigation = RoundedCornerShape(SpendwiseDimensions.navRadius)
}

object SpendwiseGlassDefaults {
    const val darkBackgroundLuminanceThreshold = 0.5f
    const val cardDarkTopAlpha = 0.68f
    const val cardDarkBottomAlpha = 0.44f
    const val cardLightTopAlpha = 0.84f
    const val cardLightBottomAlpha = 0.64f
    const val borderDarkHighlightAlpha = 0.24f
    const val borderDarkMidAlpha = 0.10f
    const val borderDarkEdgeAlpha = 0.04f
    const val borderLightHighlightAlpha = 0.88f
    const val borderLightMidAlpha = 0.34f
    const val borderLightEdgeAlpha = 0.12f
    const val sheenDarkAlpha = 0.08f
    const val sheenLightAlpha = 0.28f
    const val dockDarkTopAlpha = 0.78f
    const val dockDarkBottomAlpha = 0.60f
    const val dockLightTopAlpha = 0.88f
    const val dockLightBottomAlpha = 0.74f
    const val drawerDarkAlpha = 0.90f
    const val drawerLightAlpha = 0.92f
    const val bannerDarkAlpha = 0.56f
    const val bannerLightAlpha = 0.68f
    const val heroDarkTopAlpha = 0.88f
    const val heroDarkBottomAlpha = 0.64f
    const val heroLightTopAlpha = 0.96f
    const val heroLightBottomAlpha = 0.86f
    const val orbDarkPrimaryAlpha = 0.34f
    const val orbDarkInfoAlpha = 0.24f
    const val orbDarkIncomeAlpha = 0.14f
    const val orbLightPrimaryAlpha = 0.46f
    const val orbLightInfoAlpha = 0.22f
    const val orbLightIncomeAlpha = 0.14f
}

object SpendwiseToastDefaults {
    val alignment: Alignment = Alignment.BottomCenter
    val successDuration = 2_600.milliseconds
    val infoDuration = 3_000.milliseconds
    val warningDuration = 3_500.milliseconds
    val errorDuration = 4_000.milliseconds
    const val maxLines = 3
    const val borderAlpha = 0.45f
    const val dismissIconAlpha = 0.7f
    const val infoDarkContainerAlpha = 0.22f
    const val infoLightContainerAlpha = 0.16f
    const val warningDarkContainerAlpha = 0.22f
    const val warningLightContainerAlpha = 0.16f
    const val darkBackgroundLuminanceThreshold = 0.5f
    const val glassSurfaceDarkAlpha = 0.80f
    const val glassSurfaceLightAlpha = 0.86f
    const val successTestTag = "app-toast-success"
    const val infoTestTag = "app-toast-info"
    const val warningTestTag = "app-toast-warning"
    const val errorTestTag = "app-toast-error"
    const val bottomOffsetAnimationLabel = "toast-bottom-offset"
}

enum class AppToastType {
    SUCCESS,
    INFO,
    WARNING,
    ERROR
}

data class AppToastMessage(
    val type: AppToastType,
    val message: String? = null,
    @StringRes val messageRes: Int? = null,
    @StringRes val argumentRes: Int? = null
)

object AppToast {
    private val _events = MutableSharedFlow<AppToastMessage>(extraBufferCapacity = 16)
    val events: SharedFlow<AppToastMessage> = _events.asSharedFlow()

    fun showSuccess(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.SUCCESS, message, messageRes, argumentRes)

    fun showInfo(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.INFO, message, messageRes, argumentRes)

    fun showWarning(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.WARNING, message, messageRes, argumentRes)

    fun showError(
        message: String? = null,
        @StringRes messageRes: Int? = null,
        @StringRes argumentRes: Int? = null
    ) = emit(AppToastType.ERROR, message, messageRes, argumentRes)

    private fun emit(
        type: AppToastType,
        message: String?,
        @StringRes messageRes: Int?,
        @StringRes argumentRes: Int?
    ) {
        _events.tryEmit(
            AppToastMessage(
                type = type,
                message = message?.takeIf(String::isNotBlank),
                messageRes = messageRes,
                argumentRes = argumentRes
            )
        )
    }
}
