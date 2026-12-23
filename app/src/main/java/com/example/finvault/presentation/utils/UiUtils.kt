package com.example.finvault.presentation.utils

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.net.toUri
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AppearanceMode
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.ImportedTransaction
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.domain.model.Wallet
import com.example.finvault.domain.model.WalletCalculations
import com.example.finvault.domain.model.WalletSummary
import com.example.finvault.domain.model.WalletType
import com.example.finvault.domain.usecase.DisplayTransaction
import com.example.finvault.presentation.screens.AccountAccessEffect
import com.example.finvault.presentation.screens.AccountAccessIntent
import com.example.finvault.presentation.screens.AccountAccessScreen
import com.example.finvault.presentation.viewmodel.AccountAccessViewModel
import com.example.finvault.presentation.screens.AnalysisScreen
import com.example.finvault.presentation.viewmodel.AnalysisViewModel
import com.example.finvault.presentation.viewmodel.WalletsViewModel
import com.example.finvault.presentation.screens.DocumentVaultScreen
import com.example.finvault.presentation.viewmodel.DocumentVaultViewModel
import com.example.finvault.presentation.screens.EmiEffect
import com.example.finvault.presentation.screens.EmiIntent
import com.example.finvault.presentation.screens.EmiScreen
import com.example.finvault.presentation.viewmodel.EmiViewModel
import com.example.finvault.presentation.screens.EntriesIntent
import com.example.finvault.presentation.screens.EntriesScreen
import com.example.finvault.presentation.viewmodel.EntriesViewModel
import com.example.finvault.presentation.screens.HomeScreen
import com.example.finvault.presentation.viewmodel.HomeViewModel
import com.example.finvault.presentation.screens.NotificationsScreen
import com.example.finvault.presentation.viewmodel.NotificationsViewModel
import com.example.finvault.presentation.screens.SettingsScreen
import com.example.finvault.presentation.viewmodel.FinVaultViewModel
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

enum class FinVaultDestination(
    val route: String,
    val titleRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home),
    ENTRIES("entries", R.string.nav_entries, Icons.AutoMirrored.Filled.List),
    EMIS("emis", R.string.nav_emis, Icons.Filled.DateRange),
    ANALYSIS("analysis", R.string.nav_analysis, FinVaultGlyphs.analysis),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings);

    companion object {
        fun fromRoute(route: String?) = entries.firstOrNull { it.route == route } ?: HOME
    }
}

private const val ACCOUNT_ACCESS_ROUTE = "account-access"
private const val NOTIFICATIONS_ROUTE = "notifications"
private const val DOCUMENT_VAULT_ROUTE = "document-vault"
private const val SPLASH_TAG = "finvault-splash"
@Suppress("SpellCheckingInspection")
private const val NAV_RAIL_TAG = "finvault-nav-rail"
@Suppress("SpellCheckingInspection")
private const val DRAWER_TAG = "finvault-drawer"

@Composable
fun FinVaultApp(
    viewModel: FinVaultViewModel = hiltViewModel(),
    openNotificationsTrigger: Int = 0,
    openAddEntryTrigger: Int = 0,
    openAnalysisTrigger: Int = 0,
    openEmisTrigger: Int = 0,
    sharedImportUri: String? = null,
    onSharedImportConsumed: () -> Unit = {},
    pendingResetToken: String? = null,
    onResetTokenConsumed: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var toastBottomOffset by remember { mutableStateOf(0.dp) }

    DisposableEffect(context, uiState.appLockPreferences.isActive) {
        val window = context.findActivity()?.window
        val secureEnabled = uiState.appLockPreferences.isActive
        if (secureEnabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (secureEnabled) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onIntent(FinVaultIntent.AppLockBackgrounded)
                Lifecycle.Event.ON_START -> viewModel.onIntent(FinVaultIntent.AppLockResumed)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    FinVaultTheme(mode = uiState.themeMode) {
        val themeTag = if (uiState.themeMode.usesDarkColors(isSystemInDarkTheme())) {
            "app-theme-dark"
        } else {
            "app-theme-light"
        }

        FinVaultLiquidBackdrop {
            when (val session = uiState.authSessionState) {
                AuthSessionState.Loading -> FinVaultSplashScreen(
                    themeTag = themeTag
                )
                AuthSessionState.SignedOut -> FinVaultAuthGate(
                    themeTag = themeTag,
                    pendingResetToken = pendingResetToken,
                    onResetTokenConsumed = onResetTokenConsumed
                )
                is AuthSessionState.SignedIn -> {
                    FinVaultScaffold(
                        account = session.account,
                        uiState = uiState,
                        viewModel = viewModel,
                        themeTag = themeTag,
                        openNotificationsTrigger = openNotificationsTrigger,
                        openAddEntryTrigger = openAddEntryTrigger,
                        openAnalysisTrigger = openAnalysisTrigger,
                        openEmisTrigger = openEmisTrigger,
                        sharedImportUri = sharedImportUri,
                        onSharedImportConsumed = onSharedImportConsumed,
                    ) { toastBottomOffset = it }
                    if (uiState.isAppLocked) {
                        AppLockOverlay(
                            useBiometric = uiState.appLockPreferences.useBiometric,
                            onVerifyPin = viewModel::verifyAppLockPin,
                            onUnlocked = { viewModel.onIntent(FinVaultIntent.AppLockUnlocked) },
                            canResetWithPassword = session.account.hasPassword,
                            onResetWithPassword = viewModel::resetAppLockWithPassword,
                        )
                    }
                }
            }
            FinVaultToastHost(bottomOffset = toastBottomOffset)
        }
    }
}

@Composable
private fun FinVaultSplashScreen(
    themeTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(themeTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.testTag(SPLASH_TAG),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            FinVaultBrandLogo(
                size = FinVaultDimensions.splashLogo,
                shape = FinVaultShapes.splashLogo,
                elevation = FinVaultDimensions.navElevation
            )
            Spacer(modifier = Modifier.height(FinVaultSpacing.xs))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(FinVaultSpacing.md))
            CircularProgressIndicator(
                modifier = Modifier.size(FinVaultDimensions.iconLg),
                strokeWidth = FinVaultDimensions.strokeWidth,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun FinVaultAuthGate(
    themeTag: String,
    pendingResetToken: String? = null,
    onResetTokenConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val accountViewModel: AccountAccessViewModel = hiltViewModel(key = "auth-gate")
    LaunchedEffect(accountViewModel) {
        accountViewModel.observeSession()
    }
    LaunchedEffect(accountViewModel, context) {
        accountViewModel.effects.collect { effect ->
            when (effect) {
                is AccountAccessEffect.ShowDevOtpNotification -> {
                    FinVaultSystemNotifier.postDevPasswordResetNotification(
                        context = context,
                        title = context.getString(R.string.auth_dev_otp_notification_title),
                        body = context.getString(R.string.auth_dev_otp_notification_body, effect.code)
                    )
                }
                is AccountAccessEffect.ShowDevResetLinkNotification -> {
                    FinVaultSystemNotifier.postDevPasswordResetNotification(
                        context = context,
                        title = context.getString(R.string.auth_dev_link_notification_title),
                        body = context.getString(R.string.auth_dev_link_notification_body),
                        deepLink = effect.deepLink
                    )
                }
            }
        }
    }
    LaunchedEffect(pendingResetToken) {
        if (!pendingResetToken.isNullOrBlank()) {
            accountViewModel.onIntent(AccountAccessIntent.PasswordResetLinkOpened(pendingResetToken))
            onResetTokenConsumed()
        }
    }
    val state by accountViewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = Color.Transparent
    ) { insets ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .testTag(themeTag)
        ) {
            AccountAccessScreen(
                state = state,
                onIntent = accountViewModel::onIntent,
                onBack = null
            )
        }
    }
}

@Composable
private fun FinVaultScaffold(
    account: UserAccount,
    uiState: FinVaultUiState,
    viewModel: FinVaultViewModel,
    themeTag: String,
    openNotificationsTrigger: Int,
    openAddEntryTrigger: Int,
    openAnalysisTrigger: Int,
    openEmisTrigger: Int,
    sharedImportUri: String?,
    onSharedImportConsumed: () -> Unit,
    onToastBottomOffsetChanged: (Dp) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = (currentRoute != ACCOUNT_ACCESS_ROUTE) &&
        (currentRoute != NOTIFICATIONS_ROUTE) &&
        (currentRoute != DOCUMENT_VAULT_ROUTE)
    val selectedDestination = FinVaultDestination.fromRoute(currentRoute)
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    var tabBottomBarHeight by remember { mutableStateOf(0.dp) }
    var handledNotificationTrigger by remember { mutableIntStateOf(0) }
    var handledAddEntryTrigger by remember { mutableIntStateOf(0) }
    var handledAnalysisTrigger by remember { mutableIntStateOf(0) }
    var handledEmisTrigger by remember { mutableIntStateOf(0) }
    var pendingAddEntry by remember { mutableStateOf(false) }
    var pendingSharedUri by remember { mutableStateOf<String?>(null) }
    var pendingCategoryFilter by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openNotificationsTrigger) {
        if (openNotificationsTrigger > handledNotificationTrigger) {
            handledNotificationTrigger = openNotificationsTrigger
            navController.navigate(NOTIFICATIONS_ROUTE) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(openAddEntryTrigger) {
        if (openAddEntryTrigger > handledAddEntryTrigger) {
            handledAddEntryTrigger = openAddEntryTrigger
            pendingAddEntry = true
            navController.navigateTo(FinVaultDestination.ENTRIES)
        }
    }

    LaunchedEffect(openAnalysisTrigger) {
        if (openAnalysisTrigger > handledAnalysisTrigger) {
            handledAnalysisTrigger = openAnalysisTrigger
            navController.navigateTo(FinVaultDestination.ANALYSIS)
        }
    }

    LaunchedEffect(openEmisTrigger) {
        if (openEmisTrigger > handledEmisTrigger) {
            handledEmisTrigger = openEmisTrigger
            navController.navigateTo(FinVaultDestination.EMIS)
        }
    }

    LaunchedEffect(sharedImportUri) {
        if (!sharedImportUri.isNullOrBlank()) {
            pendingSharedUri = sharedImportUri
            onSharedImportConsumed()
            navController.navigateTo(FinVaultDestination.ENTRIES)
        }
    }

    val openDrawer: () -> Unit = {
        coroutineScope.launch { drawerState.open() }
    }

    LaunchedEffect(showBottomBar, tabBottomBarHeight) {
        onToastBottomOffsetChanged(if (showBottomBar) tabBottomBarHeight else 0.dp)
    }

    DisposableEffect(Unit) {
        onDispose { onToastBottomOffsetChanged(0.dp) }
    }

    BackHandler(enabled = drawerState.isOpen) {
        coroutineScope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showBottomBar,
        drawerContent = {
            FinVaultDrawerSheet(
                account = account,
                selected = selectedDestination,
                isAccountRoute = currentRoute == ACCOUNT_ACCESS_ROUTE,
                isNotificationsRoute = currentRoute == NOTIFICATIONS_ROUTE,
                isVaultRoute = currentRoute == DOCUMENT_VAULT_ROUTE,
                currencySymbol = uiState.currencyPreferences.currency.symbol,
                currencyBadge = "${uiState.currencyPreferences.currency.code} ${uiState.currencyPreferences.currency.symbol}",
                onNavigate = { destination ->
                    coroutineScope.launch { drawerState.close() }
                    navController.navigateTo(destination)
                },
                onOpenVault = {
                    coroutineScope.launch { drawerState.close() }
                    if (currentRoute != DOCUMENT_VAULT_ROUTE) {
                        navController.navigate(DOCUMENT_VAULT_ROUTE) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenNotifications = {
                    coroutineScope.launch { drawerState.close() }
                    if (currentRoute != NOTIFICATIONS_ROUTE) {
                        navController.navigate(NOTIFICATIONS_ROUTE) {
                            launchSingleTop = true
                        }
                    }
                },
                onOpenAccount = {
                    coroutineScope.launch { drawerState.close() }
                    if (currentRoute != ACCOUNT_ACCESS_ROUTE) {
                        navController.navigate(ACCOUNT_ACCESS_ROUTE) {
                            launchSingleTop = true
                        }
                    }
                },
                onClose = { coroutineScope.launch { drawerState.close() } }
            )
        }
    ) {
        CompositionLocalProvider(LocalOpenDrawer provides openDrawer) {
            val windowWidthDp = with(LocalDensity.current) {
                LocalWindowInfo.current.containerSize.width.toDp()
            }
            val useNavRail = AdaptiveLayout.isExpandedWidth(windowWidthDp.value.toInt())

            Scaffold(
                containerColor = Color.Transparent
            ) { insets ->
                val tabBottomPadding = if (useNavRail) 0.dp else tabBottomBarHeight
                if (useNavRail) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(themeTag)
                    ) {
                        if (showBottomBar) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(top = insets.calculateTopPadding(), bottom = insets.calculateBottomPadding())
                                    .testTag(NAV_RAIL_TAG)
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                FinVaultDestination.entries.forEach { destination ->
                                    NavigationRailItem(
                                        selected = selectedDestination == destination,
                                        onClick = { navController.navigateTo(destination) },
                                        icon = {
                                            Icon(
                                                imageVector = destination.icon,
                                                contentDescription = stringResource(destination.titleRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(destination.titleRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            FinVaultNavHost(
                                navController = navController,
                                account = account,
                                uiState = uiState,
                                viewModel = viewModel,
                                contentPadding = insets,
                                bottomBarOffset = tabBottomPadding,
                                pendingAddEntry = pendingAddEntry,
                                onAddEntryConsumed = { pendingAddEntry = false },
                                pendingSharedUri = pendingSharedUri,
                                onSharedUriConsumed = { pendingSharedUri = null },
                                pendingCategoryFilter = pendingCategoryFilter,
                                onCategoryFilterConsumed = { pendingCategoryFilter = null },
                                onDrillDownCategory = { category ->
                                    pendingCategoryFilter = category
                                    navController.navigateTo(FinVaultDestination.ENTRIES)
                                }
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(themeTag)
                    ) {
                        FinVaultNavHost(
                            navController = navController,
                            account = account,
                            uiState = uiState,
                            viewModel = viewModel,
                            contentPadding = insets,
                            bottomBarOffset = tabBottomPadding,
                            pendingAddEntry = pendingAddEntry,
                            onAddEntryConsumed = { pendingAddEntry = false },
                            pendingSharedUri = pendingSharedUri,
                            onSharedUriConsumed = { pendingSharedUri = null },
                            pendingCategoryFilter = pendingCategoryFilter,
                            onCategoryFilterConsumed = { pendingCategoryFilter = null },
                            onDrillDownCategory = { category ->
                                pendingCategoryFilter = category
                                navController.navigateTo(FinVaultDestination.ENTRIES)
                            }
                        )
                        AnimatedVisibility(
                            visible = showBottomBar,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = slideInVertically(
                                animationSpec = tween(220),
                                initialOffsetY = { it }
                            ) + fadeIn(tween(220)),
                            exit = slideOutVertically(
                                animationSpec = tween(180),
                                targetOffsetY = { it }
                            ) + fadeOut(tween(180))
                        ) {
                            FinVaultBottomNavigation(
                                selected = selectedDestination,
                                onSelect = { navController.navigateTo(it) },
                                onHeightChanged = { tabBottomBarHeight = it }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinVaultDrawerSheet(
    account: UserAccount,
    selected: FinVaultDestination,
    isAccountRoute: Boolean,
    isNotificationsRoute: Boolean,
    isVaultRoute: Boolean,
    currencySymbol: String,
    currencyBadge: String,
    onNavigate: (FinVaultDestination) -> Unit,
    onOpenVault: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccount: () -> Unit,
    onClose: () -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val accountSubtitle = account.email.ifBlank {
        account.mobileNumber.ifBlank { account.username }
    }
    val initial = account.fullName.trim().firstOrNull()?.uppercaseChar()?.toString()
        ?: accountSubtitle.firstOrNull()?.uppercaseChar()?.toString()
        ?: "S"
    val headerGradient = if (isDark) {
        listOf(
            colorResource(R.color.brand_container_dark).copy(alpha = 0.92f),
            colorResource(R.color.surface_variant_dark).copy(alpha = 0.78f)
        )
    } else {
        listOf(
            colorResource(R.color.brand_light).copy(alpha = 0.96f),
            colorResource(R.color.information_light).copy(alpha = 0.88f)
        )
    }
    val headerContent = if (isDark) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
    val headerMuted = headerContent.copy(alpha = 0.74f)
    val headerBorder = finvaultGlassBorder(
        isDark = isDark,
        accentColor = if (isDark) MaterialTheme.colorScheme.primary else Color.White
    )
    val headerOverlay = headerContent.copy(alpha = if (isDark) 0.12f else 0.16f)
    val providerLabel = stringResource(
        when (account.provider) {
            AuthProvider.GOOGLE -> R.string.auth_provider_google
            AuthProvider.FACEBOOK -> R.string.auth_provider_facebook
            AuthProvider.LOCAL -> R.string.auth_provider_local
        }
    )

    ModalDrawerSheet(
        modifier = Modifier
            .width(FinVaultDimensions.drawerWidth)
            .border(
                FinVaultDimensions.hairline,
                finvaultGlassBorder(isDark = isDark),
                RectangleShape
            )
            .testTag(DRAWER_TAG),
        drawerContainerColor = MaterialTheme.colorScheme.surface.copy(
            alpha = if (isDark) FinVaultGlassDefaults.drawerDarkAlpha else FinVaultGlassDefaults.drawerLightAlpha
        ),
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(finvaultGlassSheen(isDark = isDark))
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = FinVaultSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                FinVaultBrandLogo(
                    size = FinVaultDimensions.sectionIconBadge,
                    shape = FinVaultShapes.badge
                )
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FinVaultGlassIconButton(
                    onClick = onClose,
                    icon = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(FinVaultDimensions.navIconUnselected)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(FinVaultShapes.card)
                    .background(Brush.linearGradient(headerGradient))
                    .background(finvaultGlassSheen(isDark = isDark))
                    .border(FinVaultDimensions.hairline, headerBorder, FinVaultShapes.card)
                    .clickable(role = Role.Button, onClick = onOpenAccount)
                    .padding(FinVaultSpacing.md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(FinVaultDimensions.buttonHeight)
                            .clip(CircleShape)
                            .background(headerOverlay)
                            .border(
                                FinVaultDimensions.strokeWidth,
                                headerContent.copy(alpha = 0.28f),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) MaterialTheme.colorScheme.onBackground else Color.White
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                    ) {
                        Text(
                            text = account.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) MaterialTheme.colorScheme.onBackground else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (accountSubtitle.isNotBlank()) {
                            Text(
                                text = accountSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = headerMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = headerOverlay,
                            border = BorderStroke(
                                FinVaultDimensions.hairline,
                                headerContent.copy(alpha = 0.16f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = FinVaultSpacing.xs,
                                    vertical = 2.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colorResource(R.color.income_dark))
                                )
                                Text(
                                    text = providerLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = headerContent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = headerMuted,
                        modifier = Modifier.size(FinVaultDimensions.iconMd)
                    )
                }
            }

            Spacer(modifier = Modifier.height(FinVaultSpacing.xs))

            Text(
                text = stringResource(R.string.drawer_section_navigation).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                modifier = Modifier.padding(
                    horizontal = FinVaultSpacing.xs,
                    vertical = FinVaultSpacing.xxs
                )
            )

            FinVaultDestination.entries.forEach { destination ->
                val isSelected = !isAccountRoute && !isNotificationsRoute && selected == destination
                DrawerNavRow(
                    label = stringResource(destination.titleRes),
                    icon = destination.icon,
                    selected = isSelected,
                    onClick = { onNavigate(destination) },
                    modifier = Modifier.testTag("drawer-nav-${destination.name.lowercase()}")
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = FinVaultSpacing.xs),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = stringResource(R.string.drawer_section_account).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                modifier = Modifier.padding(
                    horizontal = FinVaultSpacing.xs,
                    vertical = FinVaultSpacing.xxs
                )
            )

            DrawerNavRow(
                label = stringResource(R.string.vault_drawer_item),
                icon = FinVaultGlyphs.shieldLock,
                selected = isVaultRoute,
                onClick = onOpenVault,
                showTrailingArrow = true,
                modifier = Modifier.testTag("drawer-nav-vault")
            )

            DrawerNavRow(
                label = stringResource(R.string.notifications_screen_title),
                icon = Icons.Filled.Notifications,
                selected = isNotificationsRoute,
                onClick = onOpenNotifications,
                showTrailingArrow = true,
                modifier = Modifier.testTag("drawer-nav-notifications")
            )

            DrawerNavRow(
                label = stringResource(R.string.drawer_account_item),
                icon = Icons.Filled.Person,
                selected = isAccountRoute,
                onClick = onOpenAccount,
                showTrailingArrow = true,
                modifier = Modifier.testTag("drawer-nav-account")
            )

            Spacer(modifier = Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(FinVaultShapes.compact)
                    .background(finvaultGlassSurfaceBrush(isDark = isDark))
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(isDark = isDark),
                        FinVaultShapes.compact
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = FinVaultGlyphs.shieldLock,
                            contentDescription = null,
                            tint = colorResource(
                                if (isDark) R.color.income_dark else R.color.income_light
                            ),
                            modifier = Modifier.size(FinVaultDimensions.iconXxs)
                        )
                        Text(
                            text = stringResource(R.string.drawer_footer_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = FinVaultShapes.badge,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(
                            alpha = if (isDark) 0.70f else 0.85f
                        ),
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            finvaultGlassBorder(
                                isDark = isDark,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    ) {
                        Text(
                            text = currencyBadge,
                            modifier = Modifier.padding(
                                horizontal = FinVaultSpacing.xs,
                                vertical = FinVaultSpacing.xxs
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showTrailingArrow: Boolean = false
) {
    val isDark = isFinVaultDarkSurface()
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.68f)
    } else {
        Color.Transparent
    }
    val borderStroke = if (selected) {
        BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(
                isDark = isDark,
                accentColor = MaterialTheme.colorScheme.primary
            )
        )
    } else {
        null
    }
    val iconBadgeColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val iconTint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = FinVaultDimensions.buttonHeight)
            .semantics { this.selected = selected },
        shape = FinVaultShapes.compact,
        color = containerColor,
        border = borderStroke
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.xs, vertical = FinVaultSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(FinVaultDimensions.iconLg)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            } else {
                Spacer(modifier = Modifier.width(3.dp))
            }
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.navIconUnselected)
                    .clip(FinVaultShapes.badge)
                    .background(iconBadgeColor)
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(
                            isDark = isDark,
                            accentColor = if (selected) MaterialTheme.colorScheme.primary else null
                        ),
                        FinVaultShapes.badge
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(FinVaultDimensions.iconMd)
                )
            }
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showTrailingArrow) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(FinVaultDimensions.iconMd)
                )
            }
        }
    }
}

@Composable
private fun FinVaultNavHost(
    navController: NavHostController,
    account: UserAccount,
    uiState: FinVaultUiState,
    viewModel: FinVaultViewModel,
    contentPadding: PaddingValues,
    bottomBarOffset: Dp,
    pendingAddEntry: Boolean,
    onAddEntryConsumed: () -> Unit,
    pendingSharedUri: String?,
    onSharedUriConsumed: () -> Unit,
    pendingCategoryFilter: String?,
    onCategoryFilterConsumed: () -> Unit,
    onDrillDownCategory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabContentModifier = Modifier
        .fillMaxSize()
        .widthIn(max = AdaptiveLayout.MAX_CONTENT_WIDTH_DP.dp)
        .padding(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + bottomBarOffset
        )
    val fullScreenModifier = Modifier
        .fillMaxSize()
        .padding(contentPadding)
    NavHost(
        navController = navController,
        startDestination = FinVaultDestination.HOME.route,
        modifier = modifier.fillMaxSize(),
        enterTransition = {
            if (targetState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                targetState.destination.route == NOTIFICATIONS_ROUTE ||
                targetState.destination.route == DOCUMENT_VAULT_ROUTE
            ) {
                slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(220))
            } else {
                fadeIn(animationSpec = tween(180))
            }
        },
        exitTransition = {
            if (targetState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                targetState.destination.route == NOTIFICATIONS_ROUTE ||
                targetState.destination.route == DOCUMENT_VAULT_ROUTE
            ) {
                fadeOut(animationSpec = tween(220))
            } else {
                fadeOut(animationSpec = tween(150))
            }
        },
        popEnterTransition = {
            if (initialState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                initialState.destination.route == NOTIFICATIONS_ROUTE ||
                initialState.destination.route == DOCUMENT_VAULT_ROUTE
            ) {
                fadeIn(animationSpec = tween(220))
            } else {
                fadeIn(animationSpec = tween(180))
            }
        },
        popExitTransition = {
            if (initialState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                initialState.destination.route == NOTIFICATIONS_ROUTE ||
                initialState.destination.route == DOCUMENT_VAULT_ROUTE
            ) {
                slideOutHorizontally(animationSpec = tween(240)) { it } + fadeOut(tween(200))
            } else {
                fadeOut(animationSpec = tween(150))
            }
        }
    ) {
        composable(FinVaultDestination.HOME.route) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            val walletsViewModel: WalletsViewModel = hiltViewModel()
            LaunchedEffect(homeViewModel) {
                homeViewModel.observeData()
            }
            val state by homeViewModel.uiState.collectAsStateWithLifecycle()
            val transactions by homeViewModel.transactions.collectAsStateWithLifecycle()
            val emiPlans by homeViewModel.emiPlans.collectAsStateWithLifecycle()
            val wallets by walletsViewModel.wallets.collectAsStateWithLifecycle()
            Box(modifier = tabContentModifier) {
                HomeScreen(
                    state = state,
                    onIntent = homeViewModel::onIntent,
                    onQuickAction = { titleRes ->
                        viewModel.onIntent(FinVaultIntent.QuickActionRequested(titleRes))
                    },
                    onNavigate = { destination -> navController.navigateTo(destination) },
                    onProfileClick = {
                        navController.navigate(ACCOUNT_ACCESS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    onNotificationsClick = {
                        navController.navigate(NOTIFICATIONS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    transactions = transactions,
                    emiPlans = emiPlans,
                    budgetPreferences = uiState.budgetPreferences,
                    currencyPreferences = uiState.currencyPreferences,
                    wallets = wallets,
                    onSaveWallet = walletsViewModel::saveWallet,
                    onDeleteWallet = walletsViewModel::deleteWallet,
                )
            }
        }
        composable(FinVaultDestination.ENTRIES.route) {
            val entriesViewModel: EntriesViewModel = hiltViewModel()
            val walletsViewModel: WalletsViewModel = hiltViewModel()
            LaunchedEffect(entriesViewModel) {
                entriesViewModel.observeSession()
            }
            LaunchedEffect(pendingAddEntry) {
                if (pendingAddEntry) {
                    entriesViewModel.onIntent(EntriesIntent.AddEntryClicked)
                    onAddEntryConsumed()
                }
            }
            LaunchedEffect(pendingSharedUri) {
                if (!pendingSharedUri.isNullOrBlank()) {
                    entriesViewModel.onIntent(EntriesIntent.WorkbookSelected(pendingSharedUri))
                    onSharedUriConsumed()
                }
            }
            LaunchedEffect(pendingCategoryFilter) {
                if (!pendingCategoryFilter.isNullOrBlank()) {
                    entriesViewModel.onIntent(EntriesIntent.CategoryFilterChanged(pendingCategoryFilter))
                    onCategoryFilterConsumed()
                }
            }
            val state by entriesViewModel.uiState.collectAsStateWithLifecycle()
            val wallets by walletsViewModel.wallets.collectAsStateWithLifecycle()
            Box(modifier = tabContentModifier) {
                EntriesScreen(
                    state = state,
                    onIntent = entriesViewModel::onIntent,
                    currencyPreferences = uiState.currencyPreferences,
                    categoryPreferences = uiState.categoryPreferences,
                    paymentMethodPreferences = uiState.paymentMethodPreferences,
                    wallets = wallets,
                )
            }
        }
        composable(FinVaultDestination.EMIS.route) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            val emiViewModel: EmiViewModel = hiltViewModel()
            val summary by homeViewModel.summary.collectAsStateWithLifecycle()
            val emiState by emiViewModel.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current
            LaunchedEffect(emiViewModel) {
                emiViewModel.effects.collect { effect ->
                    when (effect) {
                        is EmiEffect.OpenDocument -> {
                            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(effect.uri.toUri(), "application/pdf")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            try {
                                context.startActivity(openIntent)
                            } catch (exception: ActivityNotFoundException) {
                                AppLog.e("NAVIGATION", "OpenDocument :: No PDF viewer app found", exception)
                                AppToast.showError(
                                    message = exception.message,
                                    messageRes = R.string.emi_schedule_document_open_error,
                                )
                                emiViewModel.onIntent(
                                    EmiIntent.DocumentOpenFailed(
                                        R.string.emi_schedule_document_open_error,
                                    ),
                                )
                            } catch (exception: SecurityException) {
                                AppLog.e("NAVIGATION", "OpenDocument :: Access denied opening document", exception)
                                AppToast.showError(
                                    message = exception.message,
                                    messageRes = R.string.emi_schedule_document_missing,
                                )
                                emiViewModel.onIntent(
                                    EmiIntent.DocumentOpenFailed(
                                        R.string.emi_schedule_document_missing,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
            Box(modifier = tabContentModifier) {
                EmiScreen(
                    summary = summary,
                    state = emiState,
                    onIntent = emiViewModel::onIntent,
                    currencyPreferences = uiState.currencyPreferences,
                )
            }
        }
        composable(FinVaultDestination.ANALYSIS.route) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            val analysisViewModel: AnalysisViewModel = hiltViewModel()
            val summary by homeViewModel.summary.collectAsStateWithLifecycle()
            val emiPlans by homeViewModel.emiPlans.collectAsStateWithLifecycle()
            val transactions by homeViewModel.transactions.collectAsStateWithLifecycle()
            val savingsGoals by analysisViewModel.savingsGoals.collectAsStateWithLifecycle()
            val trackedBillStates by analysisViewModel.trackedBillStates.collectAsStateWithLifecycle()
            Box(modifier = tabContentModifier) {
                AnalysisScreen(
                    summary = summary,
                    emiPlans = emiPlans,
                    currencyPreferences = uiState.currencyPreferences,
                    transactions = transactions,
                    budgetPreferences = uiState.budgetPreferences,
                    categoryPreferences = uiState.categoryPreferences,
                    onBudgetPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.BudgetPreferencesUpdated(preferences))
                    },
                    savingsGoals = savingsGoals,
                    onSaveGoal = analysisViewModel::saveGoal,
                    onContributeGoal = analysisViewModel::contributeToGoal,
                    onDeleteGoal = analysisViewModel::deleteGoal,
                    trackedBillStates = trackedBillStates,
                    onSetBillStatus = analysisViewModel::setBillStatus,
                    onDrillDownCategory = onDrillDownCategory,
                )
            }
        }
        composable(FinVaultDestination.SETTINGS.route) {
            val homeViewModel: HomeViewModel = hiltViewModel()
            val walletsViewModel: WalletsViewModel = hiltViewModel()
            val summary by homeViewModel.summary.collectAsStateWithLifecycle()
            val emiPlans by homeViewModel.emiPlans.collectAsStateWithLifecycle()
            val transactions by homeViewModel.transactions.collectAsStateWithLifecycle()
            val wallets by walletsViewModel.wallets.collectAsStateWithLifecycle()
            Box(modifier = tabContentModifier) {
                SettingsScreen(
                    themeMode = uiState.themeMode,
                    onThemeModeChange = { mode ->
                        viewModel.onIntent(FinVaultIntent.ThemeSelected(mode))
                    },
                    currencyPreferences = uiState.currencyPreferences,
                    onCurrencyPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.CurrencyPreferencesUpdated(preferences))
                    },
                    isRefreshingRates = uiState.isRefreshingRates,
                    onRefreshRates = {
                        viewModel.onIntent(FinVaultIntent.RefreshExchangeRates)
                    },
                    appLockPreferences = uiState.appLockPreferences,
                    onAppLockPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.AppLockPreferencesUpdated(preferences))
                    },
                    categoryPreferences = uiState.categoryPreferences,
                    onCategoryPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.CategoryPreferencesUpdated(preferences))
                    },
                    paymentMethodPreferences = uiState.paymentMethodPreferences,
                    onPaymentMethodPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.PaymentMethodPreferencesUpdated(preferences))
                    },
                    notificationPreferences = uiState.notificationPreferences,
                    onNotificationPreferencesChange = { preferences ->
                        viewModel.onIntent(FinVaultIntent.NotificationPreferencesUpdated(preferences))
                    },
                    entryCount = summary.transactionCount,
                    emiCount = emiPlans.size,
                    onBuildTransactionsCsv = viewModel::buildTransactionsCsv,
                    onBuildEmiCsv = viewModel::buildEmiCsv,
                    onWritePdfReport = viewModel::writePdfReport,
                    onCreateBackup = viewModel::createEncryptedBackup,
                    onRestoreBackup = { envelope, password, replaceExisting ->
                        viewModel.restoreEncryptedBackup(envelope, password, replaceExisting)
                    },
                    onOpenAccount = {
                        navController.navigate(ACCOUNT_ACCESS_ROUTE) {
                            launchSingleTop = true
                        }
                    },
                    signedInAccountName = account.fullName,
                    summary = summary,
                    wallets = wallets,
                    transactions = transactions,
                    onSaveWallet = walletsViewModel::saveWallet,
                    onDeleteWallet = walletsViewModel::deleteWallet,
                )
            }
        }
        composable(ACCOUNT_ACCESS_ROUTE) {
            val accountViewModel: AccountAccessViewModel = hiltViewModel()
            LaunchedEffect(accountViewModel) {
                accountViewModel.observeSession()
            }
            val state by accountViewModel.uiState.collectAsStateWithLifecycle()
            FinVaultLiquidBackdrop {
                Box(modifier = fullScreenModifier) {
                    AccountAccessScreen(
                        state = state,
                        onIntent = accountViewModel::onIntent,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
        composable(NOTIFICATIONS_ROUTE) {
            val notificationsViewModel: NotificationsViewModel = hiltViewModel()
            LaunchedEffect(notificationsViewModel) {
                notificationsViewModel.observeMessages()
            }
            val state by notificationsViewModel.uiState.collectAsStateWithLifecycle()
            FinVaultLiquidBackdrop {
                Box(modifier = fullScreenModifier) {
                    NotificationsScreen(
                        state = state,
                        onIntent = notificationsViewModel::onIntent,
                        onPermissionGranted = notificationsViewModel::onPermissionGranted,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
        composable(DOCUMENT_VAULT_ROUTE) {
            val vaultViewModel: DocumentVaultViewModel = hiltViewModel()
            val documents by vaultViewModel.documents.collectAsStateWithLifecycle()
            FinVaultLiquidBackdrop {
                Box(modifier = fullScreenModifier) {
                    DocumentVaultScreen(
                        documents = documents,
                        onSaveDocument = vaultViewModel::saveDocument,
                        onDeleteDocument = vaultViewModel::deleteDocument,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FinVaultBottomNavigation(
    selected: FinVaultDestination,
    onSelect: (FinVaultDestination) -> Unit,
    onHeightChanged: (Dp) -> Unit = {}
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = isFinVaultDarkSurface()
    val dockContainerColor = MaterialTheme.colorScheme.surface
    val dockBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }
    val selectedPillShape = RoundedCornerShape(22.dp)
    val selectedIndex = FinVaultDestination.entries.indexOf(selected).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .onSizeChanged { size ->
                if (size.height > 0) {
                    onHeightChanged(with(density) { size.height.toDp() })
                }
            }
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.md, vertical = FinVaultSpacing.xs),
            shape = FinVaultShapes.navigation,
            color = dockContainerColor,
            shadowElevation = if (isDark) FinVaultDimensions.navElevation else 6.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(FinVaultDimensions.hairline, dockBorderColor)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val tabWidth = maxWidth / FinVaultDestination.entries.size
                val pillOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "liquid-navigation-pill-offset"
                )
                Box(
                    modifier = Modifier
                        .offset(x = pillOffset)
                        .width(tabWidth)
                        .height(58.dp)
                        .padding(horizontal = 2.dp)
                        .clip(selectedPillShape)
                        .background(
                            if (isDark) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            }
                        )
                        .border(
                            FinVaultDimensions.hairline,
                            if (isDark) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            },
                            selectedPillShape
                        )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FinVaultDestination.entries.forEach { destination ->
                        val isSelected = selected == destination
                        val contentTint by animateColorAsState(
                            if (isSelected) {
                                if (isDark) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            animationSpec = tween(durationMillis = 180),
                            label = "liquid-navigation-tint"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(selectedPillShape)
                                .clickable(
                                    role = Role.Tab,
                                    onClick = {
                                        if (!isSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(destination)
                                    }
                                )
                                .semantics { this.selected = isSelected }
                                .testTag("nav-${destination.name.lowercase()}")
                                .animateContentSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                destination.icon,
                                contentDescription = stringResource(destination.titleRes),
                                modifier = Modifier.size(FinVaultDimensions.iconMd),
                                tint = contentTint
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                stringResource(destination.titleRes),
                                maxLines = 1,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = contentTint
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateTo(destination: FinVaultDestination) {
    navigate(destination.route) {
        popUpTo(FinVaultDestination.HOME.route) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object SignedOut : AuthSessionState
    data class SignedIn(val account: UserAccount) : AuthSessionState
}

data class FinVaultUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currencyPreferences: CurrencyPreferences = CurrencyPreferences.DEFAULT,
    val isRefreshingRates: Boolean = false,
    val appLockPreferences: AppLockPreferences = AppLockPreferences.DEFAULT,
    val isAppLocked: Boolean = false,
    val budgetPreferences: BudgetPreferences = BudgetPreferences.DEFAULT,
    val categoryPreferences: CategoryPreferences = CategoryPreferences.DEFAULT,
    val paymentMethodPreferences: PaymentMethodPreferences = PaymentMethodPreferences.DEFAULT,
    val notificationPreferences: NotificationPreferences = NotificationPreferences.DEFAULT,
    val authSessionState: AuthSessionState = AuthSessionState.Loading
)

sealed interface FinVaultIntent {
    data class ThemeSelected(val mode: ThemeMode) : FinVaultIntent
    data class CurrencyPreferencesUpdated(val preferences: CurrencyPreferences) : FinVaultIntent
    data object RefreshExchangeRates : FinVaultIntent
    data class AppLockPreferencesUpdated(val preferences: AppLockPreferences) : FinVaultIntent
    data object AppLockUnlocked : FinVaultIntent
    data object AppLockBackgrounded : FinVaultIntent
    data object AppLockResumed : FinVaultIntent
    data class BudgetPreferencesUpdated(val preferences: BudgetPreferences) : FinVaultIntent
    data class CategoryPreferencesUpdated(val preferences: CategoryPreferences) : FinVaultIntent
    data class PaymentMethodPreferencesUpdated(val preferences: PaymentMethodPreferences) : FinVaultIntent
    data class NotificationPreferencesUpdated(val preferences: NotificationPreferences) : FinVaultIntent
    data class QuickActionRequested(val titleRes: Int) : FinVaultIntent
}

sealed interface FinVaultEffect

object AdaptiveLayout {
    const val EXPANDED_WIDTH_BREAKPOINT_DP = 600
    const val TWO_PANE_WIDTH_BREAKPOINT_DP = 840
    const val MAX_CONTENT_WIDTH_DP = 960

    fun isExpandedWidth(widthDp: Int): Boolean = widthDp >= EXPANDED_WIDTH_BREAKPOINT_DP

    fun isTwoPaneWidth(widthDp: Int): Boolean = widthDp >= TWO_PANE_WIDTH_BREAKPOINT_DP
}

object FinVaultLaunchExtras {
    const val EXTRA_OPEN_ADD_ENTRY = "com.example.finvault.EXTRA_OPEN_ADD_ENTRY"
    const val EXTRA_OPEN_ANALYSIS = "com.example.finvault.EXTRA_OPEN_ANALYSIS"
    const val EXTRA_OPEN_EMIS = "com.example.finvault.EXTRA_OPEN_EMIS"
}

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
    val displaySmall = 38.sp
}

object FinVaultLineHeights {
    val micro = 14.sp
    val small = 16.sp
    val medium = 20.sp
    val large = 22.sp
    val bodyLarge = 24.sp
    val titleLarge = 26.sp
    val headlineSmall = 32.sp
    val displaySmall = 44.sp
}

object FinVaultLetterSpacing {
    val displaySmall = (-1.25).sp
    val headlineSmall = (-0.5).sp
    val titleLarge = (-0.25).sp
    val titleMedium = (-0.1).sp
    val labelMicro = 0.25.sp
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
    displaySmall = TextStyle(
        fontFamily = FinVaultFontFamilies.default,
        fontWeight = FinVaultFontWeights.bold,
        fontSize = FinVaultFontSizes.displaySmall,
        lineHeight = FinVaultLineHeights.displaySmall,
        letterSpacing = FinVaultLetterSpacing.displaySmall,
        fontFeatureSettings = TABULAR_NUMERALS_FEATURE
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
        lineHeight = FinVaultLineHeights.small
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

object FinVaultGlyphs {
    val analysis: ImageVector by lazy {
        Builder(
            name = "Analysis",
            defaultWidth = FinVaultDimensions.icon,
            defaultHeight = FinVaultDimensions.icon,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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
        ).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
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

@Composable
fun VisibilityGlyph(
    visible: Boolean,
    modifier: Modifier = Modifier,
    tint: Color
) {
    Canvas(modifier = modifier.size(FinVaultDimensions.icon)) {
        val scale = size.width / 24f
        val eye = Path().apply {
            moveTo(2.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 3f * scale, 21.5f * scale, 12f * scale)
            quadraticTo(12f * scale, 21f * scale, 2.5f * scale, 12f * scale)
        }
        drawPath(
            path = eye,
            color = tint,
            style = Stroke(width = FinVaultDimensions.eyeStroke.toPx(), cap = StrokeCap.Round)
        )
        drawCircle(
            color = tint,
            radius = 3f * scale,
            center = androidx.compose.ui.geometry.Offset(12f * scale, 12f * scale),
            style = Stroke(width = FinVaultDimensions.eyeStroke.toPx())
        )
        if (!visible) {
            drawLine(
                color = tint,
                start = androidx.compose.ui.geometry.Offset(4f * scale, 20f * scale),
                end = androidx.compose.ui.geometry.Offset(20f * scale, 4f * scale),
                strokeWidth = FinVaultDimensions.eyeStroke.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun isFinVaultDarkSurface(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < FinVaultGlassDefaults.darkBackgroundLuminanceThreshold

@Composable
fun finvaultGlassBorder(
    isDark: Boolean = isFinVaultDarkSurface(),
    accentColor: Color? = null
): Brush {
    val highlight = if (isDark) {
        Color.White.copy(alpha = FinVaultGlassDefaults.borderDarkHighlightAlpha)
    } else {
        Color.White.copy(alpha = FinVaultGlassDefaults.borderLightHighlightAlpha)
    }
    val mid = accentColor?.copy(alpha = if (isDark) 0.28f else 0.24f)
        ?: if (isDark) {
            MaterialTheme.colorScheme.primary.copy(alpha = FinVaultGlassDefaults.borderDarkMidAlpha)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = FinVaultGlassDefaults.borderLightMidAlpha)
        }
    val edge = if (isDark) {
        Color.White.copy(alpha = FinVaultGlassDefaults.borderDarkEdgeAlpha)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = FinVaultGlassDefaults.borderLightEdgeAlpha)
    }
    return Brush.linearGradient(
        colorStops = arrayOf(
            0f to highlight,
            0.48f to mid,
            1f to edge
        )
    )
}

@Composable
fun finvaultGlassSurfaceBrush(
    isDark: Boolean = isFinVaultDarkSurface(),
    topAlpha: Float = if (isDark) FinVaultGlassDefaults.cardDarkTopAlpha else FinVaultGlassDefaults.cardLightTopAlpha,
    bottomAlpha: Float = if (isDark) FinVaultGlassDefaults.cardDarkBottomAlpha else FinVaultGlassDefaults.cardLightBottomAlpha,
    tint: Color = MaterialTheme.colorScheme.surface
): Brush {
    val top = if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = topAlpha)
    } else {
        tint.copy(alpha = topAlpha)
    }
    val bottom = tint.copy(alpha = bottomAlpha)
    return Brush.verticalGradient(listOf(top, bottom))
}

@Composable
fun finvaultGlassSheen(isDark: Boolean = isFinVaultDarkSurface()): Brush {
    val sheenColor = Color.White.copy(
        alpha = if (isDark) FinVaultGlassDefaults.sheenDarkAlpha else FinVaultGlassDefaults.sheenLightAlpha
    )
    return Brush.linearGradient(
        colorStops = arrayOf(
            0f to sheenColor,
            0.42f to Color.Transparent,
            1f to Color.Transparent
        )
    )
}

@Composable
fun FinVaultLiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val baseColor = MaterialTheme.colorScheme.background
    val primaryOrb = colorResource(
        if (isDark) R.color.brand_container_dark else R.color.brand_container_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.orbDarkPrimaryAlpha else FinVaultGlassDefaults.orbLightPrimaryAlpha
    )
    val infoOrb = colorResource(
        if (isDark) R.color.information_dark else R.color.information_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.orbDarkInfoAlpha else FinVaultGlassDefaults.orbLightInfoAlpha
    )
    val incomeOrb = colorResource(
        if (isDark) R.color.income_dark else R.color.income_light
    ).copy(
        alpha = if (isDark) FinVaultGlassDefaults.orbDarkIncomeAlpha else FinVaultGlassDefaults.orbLightIncomeAlpha
    )
    val secondaryOrb = colorResource(
        if (isDark) R.color.brand_dark else R.color.brand_container_light
    ).copy(alpha = if (isDark) 0.16f else 0.36f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrb, primaryOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.88f, h * 0.10f),
                    radius = w * 0.88f
                ),
                radius = w * 0.88f,
                center = Offset(w * 0.88f, h * 0.10f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(infoOrb, infoOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.10f, h * 0.38f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.10f, h * 0.38f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(incomeOrb, incomeOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.92f, h * 0.76f),
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = Offset(w * 0.92f, h * 0.76f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrb, secondaryOrb.copy(alpha = 0f)),
                    center = Offset(w * 0.22f, h * 0.96f),
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = Offset(w * 0.22f, h * 0.96f)
            )
        }
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onBackground
        ) {
            content()
        }
    }
}

@Composable
fun FinVaultCard(
    modifier: Modifier = Modifier,
    shape: Shape = FinVaultShapes.card,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isFinVaultDarkSurface()
    val glassFill = finvaultGlassSurfaceBrush(isDark = isDark)
    val glassBorder = finvaultGlassBorder(isDark = isDark)
    val glassSheen = finvaultGlassSheen(isDark = isDark)

    Box(
        modifier = modifier
            .clip(shape)
            .background(glassFill)
            .background(glassSheen)
            .border(FinVaultDimensions.hairline, glassBorder, shape)
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            Column(content = content)
        }
    }
}

val LocalOpenDrawer = staticCompositionLocalOf<(() -> Unit)?> { null }

@Composable
fun FinVaultGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val isDark = isFinVaultDarkSurface()
    Surface(
        onClick = onClick,
        modifier = modifier.size(FinVaultDimensions.avatar),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = if (isDark) 0.56f else 0.72f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark)
        )
    ) {
        Box(
            modifier = Modifier.background(finvaultGlassSheen(isDark = isDark)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(FinVaultDimensions.iconLg)
            )
        }
    }
}

@Composable
fun FinVaultGlassPill(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dotColor: Color? = null,
    accentColor: Color? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val isDark = isFinVaultDarkSurface()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = (accentColor ?: MaterialTheme.colorScheme.surface).copy(
            alpha = if (isDark) {
                if (accentColor != null) 0.16f else 0.52f
            } else {
                if (accentColor != null) 0.12f else 0.68f
            }
        ),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark, accentColor = accentColor)
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = FinVaultSpacing.sm,
                vertical = FinVaultSpacing.xxs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.xsDot)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(FinVaultDimensions.iconXxs),
                    tint = accentColor ?: contentColor
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FinVaultTopBar(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val openDrawer = LocalOpenDrawer.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
    ) {
        if (openDrawer != null) {
            FinVaultGlassIconButton(
                onClick = openDrawer,
                icon = Icons.Filled.Menu,
                contentDescription = stringResource(R.string.drawer_menu_accessibility),
                modifier = Modifier.testTag("drawer-menu-button")
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            subtitle?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun InfoBanner(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = FinVaultGlyphs.shieldLock
) {
    val isDark = isFinVaultDarkSurface()
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.surface.copy(
                    alpha = if (isDark) FinVaultGlassDefaults.bannerDarkAlpha else FinVaultGlassDefaults.bannerLightAlpha
                )
            )
            .background(finvaultGlassSheen(isDark = isDark))
            .border(
                FinVaultDimensions.hairline,
                finvaultGlassBorder(isDark = isDark),
                CircleShape
            )
            .padding(horizontal = FinVaultSpacing.sm, vertical = FinVaultSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.iconLg)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconXxs),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = FinVaultDimensions.touchTarget)
            ) {
                Text(actionLabel)
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(FinVaultDimensions.iconMd)
                )
            }
        }
    }
}

@Composable
fun FinancialSummaryCard(
    title: String,
    amount: String,
    supportingText: String,
    isIncome: Boolean,
    modifier: Modifier = Modifier
) {
    val color =
        if (isIncome) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    FinVaultCard(modifier) {
        Column(
            Modifier.padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.sectionIconBadge)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.14f))
                        .border(
                            FinVaultDimensions.hairline,
                            color.copy(alpha = 0.28f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isIncome) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(FinVaultDimensions.iconSm)
                    )
                }
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                amount,
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = color,
                maxLines = 1
            )
            Text(
                supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.secondary
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TransactionRow(
    transaction: DisplayTransaction,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    selected: Boolean = false,
    horizontalPadding: Dp = 0.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val isCredit = transaction.isCredit
    val tint = if (isCredit) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val selectedBackground = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }
    val rowShape = if (horizontalPadding > 0.dp) RectangleShape else FinVaultShapes.input
    val rowModifier = when {
        onClick != null && onLongClick != null -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
        onClick != null -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
        else -> modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(selectedBackground, rowShape)
            .defaultMinSize(minHeight = if (compact) FinVaultDimensions.rowCompact else FinVaultDimensions.row)
            .padding(horizontal = horizontalPadding, vertical = FinVaultSpacing.xs)
    }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) FinVaultDimensions.rowIconCompact else FinVaultDimensions.rowIcon)
                .clip(FinVaultShapes.input)
                .background(tint.copy(alpha = 0.14f))
                .border(
                    FinVaultDimensions.hairline,
                    tint.copy(alpha = 0.24f),
                    FinVaultShapes.input
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (isCredit) Icons.Filled.Add else Icons.Filled.ShoppingCart,
                contentDescription = stringResource(if (isCredit) R.string.credit_accessibility else R.string.debit_accessibility),
                tint = tint,
                modifier = Modifier.size(FinVaultDimensions.iconLg)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                transaction.description,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            val typeLabel =
                stringResource(if (isCredit) R.string.credit_accessibility else R.string.debit_accessibility).lowercase()
            Text(
                if (transaction.category.isNotBlank()) {
                    stringResource(
                        R.string.workbook_record_category_type,
                        transaction.category,
                        typeLabel
                    )
                } else {
                    stringResource(R.string.workbook_record_type, typeLabel)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                stringResource(
                    if (isCredit) R.string.positive_amount_prefix else R.string.negative_amount_prefix,
                    transaction.amount
                ),
                style = MaterialTheme.typography.labelLarge.tabular(),
                color = tint,
                maxLines = 1
            )
            Text(
                transaction.date,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
fun CategorySummaryRow(
    category: String,
    amount: String,
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                category,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(amount, style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.progressHeight)
                .clip(CircleShape),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = FinVaultDimensions.buttonHeight),
        enabled = enabled,
        shape = FinVaultShapes.compact,
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            Color.White.copy(alpha = if (enabled) 0.24f else 0.08f)
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(FinVaultDimensions.iconMd))
        Spacer(Modifier.width(FinVaultSpacing.xs))
        Text(text)
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val isDark = isFinVaultDarkSurface()
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = FinVaultDimensions.buttonHeight),
        enabled = enabled,
        shape = FinVaultShapes.compact,
        border = BorderStroke(
            FinVaultDimensions.hairline,
            finvaultGlassBorder(isDark = isDark)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(
                alpha = if (isDark) 0.45f else 0.62f
            )
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(FinVaultDimensions.iconMd))
        Spacer(Modifier.width(FinVaultSpacing.xs))
        Text(text)
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.AutoMirrored.Filled.List
) {
    val isDark = isFinVaultDarkSurface()
    FinVaultCard(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.buttonHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.26f else 0.16f),
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.42f else 0.65f)
                            )
                        )
                    )
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(
                            isDark = isDark,
                            accentColor = MaterialTheme.colorScheme.primary
                        ),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(FinVaultDimensions.icon)
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            if (message.isNotBlank()) {
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FinVaultCard {
        Column(Modifier.padding(vertical = FinVaultSpacing.xs)) {
            ThemeMode.entries.forEach { mode ->
                val modeLabel = stringResource(mode.labelRes)
                val appearanceDescription =
                    stringResource(R.string.appearance_accessibility, modeLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = FinVaultDimensions.touchTarget)
                        .semantics { contentDescription = appearanceDescription }
                        .padding(horizontal = FinVaultSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        modifier = Modifier.testTag("theme-option-${mode.name.lowercase()}"),
                        selected = selected == mode,
                        onClick = { onSelect(mode) }
                    )
                    Text(stringResource(mode.labelRes), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

@Composable
fun FinVaultBrandLogo(
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
    showBorder: Boolean = true,
    elevation: Dp = 0.dp
) {
    val isDark = isFinVaultDarkSurface()
    val logoModifier = modifier
        .size(size)
        .let { if (elevation > 0.dp) it.shadow(elevation, shape) else it }
        .clip(shape)
        .background(
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color(0xFF0B0F14),
                    0.55f to Color(0xFF111827),
                    1.0f to Color(0xFF1F2937)
                )
            )
        )
        .drawWithCache {
            val glow = Brush.radialGradient(
                colors = listOf(Color(0x38C6FF3D), Color(0x00C6FF3D)),
                center = Offset(this.size.width * 0.78f, this.size.height * 0.20f),
                radius = this.size.minDimension * 0.52f
            )
            onDrawBehind { drawRect(glow) }
        }
        .let {
            if (showBorder) {
                it.border(
                    FinVaultDimensions.hairline,
                    finvaultGlassBorder(isDark = isDark),
                    shape
                )
            } else {
                it
            }
        }
    Box(
        modifier = logoModifier,
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_finvault_foreground),
            contentDescription = stringResource(R.string.app_name),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Scale slightly past the adaptive-icon outer margin so the FV shield fills the badge crisply.
                    scaleX = 1.24f
                    scaleY = 1.24f
                }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ComponentsPreview() {
    FinVaultTheme(ThemeMode.DARK) {
        FinVaultLiquidBackdrop {
            Column(
                Modifier.padding(FinVaultSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                FinVaultBrandLogo(
                    size = 96.dp,
                    shape = FinVaultShapes.card
                )
                EmptyState(
                    title = stringResource(R.string.entries_no_data_title),
                    message = stringResource(R.string.entries_no_data_message),
                    icon = FinVaultGlyphs.fileDoc
                )
                ThemeSelector(ThemeMode.SYSTEM) {}
            }
        }
    }
}

@Composable
fun AppLockOverlay(
    useBiometric: Boolean,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier,
    canResetWithPassword: Boolean = false,
    onResetWithPassword: (suspend (String) -> Boolean)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val pinState = remember { TextFieldState() }
    var showError by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockedUntilMillis by remember { mutableLongStateOf(0L) }
    var remainingLockoutSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockedUntilMillis) {
        if (lockedUntilMillis <= 0L) {
            remainingLockoutSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            val remaining = AppLockPreferences.remainingLockoutSeconds(
                lockedUntilMillis = lockedUntilMillis,
                nowMillis = System.currentTimeMillis(),
            )
            remainingLockoutSeconds = remaining
            if (remaining <= 0) {
                lockedUntilMillis = 0L
                failedAttempts = 0
                showError = false
                break
            }
            delay(1.seconds)
        }
    }

    val isLockedOut = remainingLockoutSeconds > 0

    val biometricAvailable = remember(context) {
        canUseStrongBiometric(context)
    }
    val canPromptBiometric = useBiometric && biometricAvailable

    val launchBiometric: () -> Unit = remember(context, onUnlocked) {
        {
            val activity = context as? FragmentActivity
            if (activity != null) {
                showBiometricPrompt(
                    activity = activity,
                    onSuccess = onUnlocked,
                )
            }
        }
    }

    LaunchedEffect(canPromptBiometric) {
        if (canPromptBiometric) {
            launchBiometric()
        }
    }

    val isDark = isFinVaultDarkSurface()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(FinVaultSpacing.screen)
            .testTag("app-lock-overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
        ) {
            Box(
                modifier = Modifier
                    .size(FinVaultDimensions.splashLogo)
                    .clip(FinVaultShapes.splashLogo)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(
                        FinVaultDimensions.hairline,
                        finvaultGlassBorder(isDark = isDark),
                        FinVaultShapes.splashLogo,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }

            Text(
                text = stringResource(R.string.app_lock_unlock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_lock_unlock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            OutlinedSecureTextField(
                state = pinState,
                label = { Text(stringResource(R.string.app_lock_pin_label)) },
                isError = showError || isLockedOut,
                enabled = !isLockedOut,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-pin-input"),
            )

            Button(
                onClick = {
                    val candidate = pinState.text.toString().trim()
                    if (onVerifyPin(candidate)) {
                        showError = false
                        failedAttempts = 0
                        lockedUntilMillis = 0L
                        pinState.clearText()
                        onUnlocked()
                    } else {
                        val nextAttempts = failedAttempts + 1
                        failedAttempts = nextAttempts
                        showError = true
                        if (nextAttempts >= AppLockPreferences.LOCKOUT_MAX_ATTEMPTS) {
                            lockedUntilMillis = System.currentTimeMillis() +
                                AppLockPreferences.LOCKOUT_DURATION_SECONDS * 1_000L
                            remainingLockoutSeconds = AppLockPreferences.LOCKOUT_DURATION_SECONDS
                            pinState.clearText()
                            AppToast.showError(
                                message = resources.getString(
                                    R.string.app_lock_error_lockout,
                                    AppLockPreferences.LOCKOUT_DURATION_SECONDS
                                )
                            )
                        } else {
                            AppToast.showError(messageRes = R.string.app_lock_error_wrong_pin)
                        }
                    }
                },
                enabled = !isLockedOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app-lock-unlock-button"),
            ) {
                Text(stringResource(R.string.app_lock_unlock_action))
            }

            if (canPromptBiometric) {
                Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
                OutlinedButton(
                    onClick = launchBiometric,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.app_lock_use_biometric_action))
                }
            }

            if (canResetWithPassword && onResetWithPassword != null) {
                TextButton(
                    onClick = { showResetDialog = true },
                    modifier = Modifier.testTag("app-lock-forgot-pin-button"),
                ) {
                    Text(stringResource(R.string.app_lock_forgot_pin_action))
                }
            }
        }
    }

    if (showResetDialog && onResetWithPassword != null) {
        val passwordState = remember { TextFieldState() }
        var resetError by remember { mutableStateOf(false) }
        var isResetting by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!isResetting) showResetDialog = false },
            title = { Text(stringResource(R.string.app_lock_reset_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                    Text(
                        text = stringResource(R.string.app_lock_reset_message),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedSecureTextField(
                        state = passwordState,
                        label = { Text(stringResource(R.string.app_lock_reset_password_label)) },
                        isError = resetError,
                        enabled = !isResetting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app-lock-reset-password-input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val candidate = passwordState.text.toString()
                        isResetting = true
                        resetError = false
                        scope.launch {
                            val resetSucceeded = onResetWithPassword(candidate)
                            isResetting = false
                            if (resetSucceeded) {
                                passwordState.clearText()
                                showResetDialog = false
                                onUnlocked()
                            } else {
                                resetError = true
                                AppToast.showError(
                                    messageRes = R.string.app_lock_reset_error_wrong_password
                                )
                            }
                        }
                    },
                    enabled = !isResetting,
                    modifier = Modifier.testTag("app-lock-reset-confirm-button"),
                ) {
                    Text(stringResource(R.string.app_lock_reset_confirm_action))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    enabled = !isResetting,
                ) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

fun canUseStrongBiometric(context: android.content.Context): Boolean {
    val manager = BiometricManager.from(context)
    val result = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    return result == BiometricManager.BIOMETRIC_SUCCESS
}

private fun showBiometricPrompt(
    activity: FragmentActivity,
    onSuccess: () -> Unit,
) {
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(activity.getString(R.string.app_lock_biometric_prompt_title))
        .setSubtitle(activity.getString(R.string.app_lock_biometric_prompt_subtitle))
        .setNegativeButtonText(activity.getString(R.string.app_lock_biometric_prompt_negative))
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

object FinVaultToastDefaults {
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

private data class ToastStyle(
    val containerColor: Color,
    val contentColor: Color,
    val accentColor: Color,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun FinVaultToastHost(
    modifier: Modifier = Modifier,
    bottomOffset: Dp = 0.dp
) {
    val resources = LocalResources.current
    val isDark = MaterialTheme.colorScheme.background.luminance() <
        FinVaultToastDefaults.darkBackgroundLuminanceThreshold
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var activeToast by remember { mutableStateOf<Pair<AppToastMessage, String>?>(null) }
    val animatedBottomOffset by animateDpAsState(
        targetValue = if (isImeVisible) 0.dp else bottomOffset,
        label = FinVaultToastDefaults.bottomOffsetAnimationLabel
    )

    LaunchedEffect(Unit) {
        AppToast.events.collect { event ->
            val resolvedText = event.message?.takeIf(String::isNotBlank)
                ?: event.messageRes?.let { res ->
                    event.argumentRes?.let { arg ->
                        resources.getString(res, resources.getString(arg))
                    } ?: resources.getString(res)
                }
            if (!resolvedText.isNullOrBlank()) {
                activeToast = event to resolvedText
            }
        }
    }

    LaunchedEffect(activeToast) {
        val current = activeToast ?: return@LaunchedEffect
        val duration = when (current.first.type) {
            AppToastType.SUCCESS -> FinVaultToastDefaults.successDuration
            AppToastType.INFO -> FinVaultToastDefaults.infoDuration
            AppToastType.WARNING -> FinVaultToastDefaults.warningDuration
            AppToastType.ERROR -> FinVaultToastDefaults.errorDuration
        }
        delay(duration)
        activeToast = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .padding(
                start = FinVaultSpacing.md,
                end = FinVaultSpacing.md,
                top = FinVaultSpacing.sm,
                bottom = animatedBottomOffset + FinVaultSpacing.sm
            ),
        contentAlignment = FinVaultToastDefaults.alignment
    ) {
        val current = activeToast
        AnimatedVisibility(
            visible = current != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            if (current != null) {
                val event = current.first
                val text = current.second
                val style = rememberToastStyle(event.type)
                val glassAlpha = if (isDark) {
                    FinVaultToastDefaults.glassSurfaceDarkAlpha
                } else {
                    FinVaultToastDefaults.glassSurfaceLightAlpha
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(FinVaultDimensions.navElevation, FinVaultShapes.input)
                        .clip(FinVaultShapes.input)
                        .background(style.containerColor.copy(alpha = glassAlpha))
                        .background(finvaultGlassSheen(isDark = isDark))
                        .border(
                            FinVaultDimensions.hairline,
                            finvaultGlassBorder(isDark = isDark, accentColor = style.accentColor),
                            FinVaultShapes.input
                        )
                        .testTag(style.testTag)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .clickable { activeToast = null }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = FinVaultSpacing.md,
                                vertical = FinVaultSpacing.sm
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(FinVaultDimensions.sectionIconBadge)
                                .clip(CircleShape)
                                .background(style.accentColor.copy(alpha = 0.18f))
                                .border(
                                    FinVaultDimensions.hairline,
                                    style.accentColor.copy(alpha = FinVaultToastDefaults.borderAlpha),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = null,
                                tint = style.accentColor,
                                modifier = Modifier.size(FinVaultDimensions.iconSm)
                            )
                        }
                        Text(
                            text = text,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FinVaultFontWeights.medium,
                            color = style.contentColor,
                            maxLines = FinVaultToastDefaults.maxLines,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.toast_dismiss_accessibility),
                            tint = style.contentColor.copy(
                                alpha = FinVaultToastDefaults.dismissIconAlpha
                            ),
                            modifier = Modifier.size(FinVaultDimensions.iconSm)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberToastStyle(type: AppToastType): ToastStyle {
    val isDark = MaterialTheme.colorScheme.background.luminance() <
        FinVaultToastDefaults.darkBackgroundLuminanceThreshold
    val surface = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    return when (type) {
        AppToastType.SUCCESS -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            accentColor = MaterialTheme.colorScheme.tertiary,
            icon = Icons.Filled.CheckCircle,
            testTag = FinVaultToastDefaults.successTestTag
        )
        AppToastType.INFO -> {
            val accent = colorResource(
                if (isDark) R.color.information_dark else R.color.information_light
            )
            val alpha = if (isDark) {
                FinVaultToastDefaults.infoDarkContainerAlpha
            } else {
                FinVaultToastDefaults.infoLightContainerAlpha
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Info,
                testTag = FinVaultToastDefaults.infoTestTag
            )
        }
        AppToastType.WARNING -> {
            val accent = colorResource(
                if (isDark) R.color.warning_dark else R.color.warning_light
            )
            val alpha = if (isDark) {
                FinVaultToastDefaults.warningDarkContainerAlpha
            } else {
                FinVaultToastDefaults.warningLightContainerAlpha
            }
            ToastStyle(
                containerColor = accent.copy(alpha = alpha).compositeOver(surface),
                contentColor = onSurface,
                accentColor = accent,
                icon = Icons.Filled.Warning,
                testTag = FinVaultToastDefaults.warningTestTag
            )
        }
        AppToastType.ERROR -> ToastStyle(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            accentColor = MaterialTheme.colorScheme.error,
            icon = FinVaultGlyphs.errorCircle,
            testTag = FinVaultToastDefaults.errorTestTag
        )
    }
}

@Composable
fun WalletsSummaryCard(
    wallets: List<Wallet>,
    transactions: List<ImportedTransaction>,
    currencyPreferences: CurrencyPreferences,
    onSaveWallet: (Wallet) -> Unit,
    onDeleteWallet: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val summaries = remember(wallets, transactions) {
        WalletCalculations.summarize(wallets, transactions)
    }
    val netBalance = remember(summaries) {
        WalletCalculations.totalNetBalance(summaries)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeader(
                title = stringResource(R.string.wallets_title),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showAddDialog = true }) {
                Text(stringResource(R.string.wallets_add_action))
            }
        }

        FinVaultCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md),
            ) {
                if (summaries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.wallets_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.wallets_net_balance,
                            CurrencyFormatter.format(netBalance, currencyPreferences),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    summaries.forEachIndexed { index, summary ->
                        WalletSummaryRow(
                            summary = summary,
                            currencyPreferences = currencyPreferences,
                            onDelete = { onDeleteWallet(summary.wallet.id) },
                        )
                        if (index != summaries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddWalletDialog(
            onDismiss = { showAddDialog = false },
            onSave = { wallet ->
                onSaveWallet(wallet)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun WalletSummaryRow(
    summary: WalletSummary,
    currencyPreferences: CurrencyPreferences,
    onDelete: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary.wallet.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                FinVaultGlassPill(
                    label = summary.wallet.type.label,
                    dotColor = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = CurrencyFormatter.format(summary.currentBalance, currencyPreferences),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (summary.wallet.type == WalletType.CREDIT_CARD) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        val utilization = summary.creditUtilizationPercent
        if (utilization != null) {
            LinearProgressIndicator(
                progress = { (utilization / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.progressHeight)
                    .clip(FinVaultShapes.badge),
                color = if (utilization >= 80) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append(stringResource(R.string.wallets_tx_count, summary.transactionCount))
                    if (utilization != null) {
                        append(" · ")
                        append(stringResource(R.string.wallets_utilization, utilization))
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
            )
            TextButton(onClick = onDelete) {
                Text(
                    text = stringResource(R.string.emi_delete_action),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun AddWalletDialog(
    onDismiss: () -> Unit,
    onSave: (Wallet) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(WalletType.BANK) }
    var openingBalanceInput by remember { mutableStateOf("") }
    var creditLimitInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wallets_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.wallets_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.wallets_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs),
                ) {
                    WalletType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(type.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = openingBalanceInput,
                    onValueChange = { openingBalanceInput = sanitizeWalletDecimal(it) },
                    label = { Text(stringResource(R.string.wallets_opening_balance_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (selectedType == WalletType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitInput,
                        onValueChange = { creditLimitInput = sanitizeWalletDecimal(it) },
                        label = { Text(stringResource(R.string.wallets_credit_limit_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val opening = openingBalanceInput.trim().toBigDecimalOrNull() ?: BigDecimal.ZERO
                    val limit = if (selectedType == WalletType.CREDIT_CARD) {
                        creditLimitInput.trim().toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }
                    } else {
                        null
                    }
                    onSave(
                        Wallet(
                            id = UUID.randomUUID().toString(),
                            name = name.trim(),
                            type = selectedType,
                            openingBalance = opening,
                            creditLimit = limit,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.emi_save_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_action))
            }
        },
    )
}

private fun sanitizeWalletDecimal(input: String): String {
    var seenDot = false
    return buildString {
        input.forEach { ch ->
            when {
                ch.isDigit() -> append(ch)
                ch == '.' && !seenDot -> {
                    seenDot = true
                    append(ch)
                }
            }
        }
    }
}
