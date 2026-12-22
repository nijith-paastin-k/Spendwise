package com.example.spendwise.ui.navigation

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
import androidx.compose.ui.draw.shadow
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
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.domain.auth.AuthProvider
import com.example.spendwise.domain.auth.UserAccount
import com.example.spendwise.ui.account.AccountAccessScreen
import com.example.spendwise.ui.account.AccountAccessViewModel
import com.example.spendwise.ui.analysis.AnalysisScreen
import com.example.spendwise.ui.analysis.AnalysisViewModel
import com.example.spendwise.ui.wallet.WalletsViewModel
import com.example.spendwise.ui.designsystem.LocalOpenDrawer
import com.example.spendwise.ui.designsystem.SpendwiseGlassIconButton
import com.example.spendwise.ui.designsystem.SpendwiseGlyphs
import com.example.spendwise.ui.designsystem.SpendwiseLiquidBackdrop
import com.example.spendwise.ui.designsystem.SpendwiseToastHost
import com.example.spendwise.ui.designsystem.isSpendwiseDarkSurface
import com.example.spendwise.ui.designsystem.spendwiseGlassBorder
import com.example.spendwise.ui.designsystem.spendwiseGlassSheen
import com.example.spendwise.ui.designsystem.spendwiseGlassSurfaceBrush
import com.example.spendwise.ui.lock.AppLockOverlay
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseGlassDefaults
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.example.spendwise.ui.emi.EmiEffect
import com.example.spendwise.ui.emi.EmiIntent
import com.example.spendwise.ui.emi.EmiScreen
import com.example.spendwise.ui.emi.EmiViewModel
import com.example.spendwise.ui.entries.EntriesIntent
import com.example.spendwise.ui.entries.EntriesScreen
import com.example.spendwise.ui.entries.EntriesViewModel
import com.example.spendwise.ui.home.HomeScreen
import com.example.spendwise.ui.home.HomeViewModel
import com.example.spendwise.ui.notifications.NotificationsScreen
import com.example.spendwise.ui.notifications.NotificationsViewModel
import com.example.spendwise.ui.settings.SettingsScreen
import com.example.spendwise.ui.theme.SpendwiseTheme
import com.example.spendwise.ui.theme.usesDarkColors

enum class SpendwiseDestination(
    val route: String,
    val titleRes: Int,
    val icon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home),
    ENTRIES("entries", R.string.nav_entries, Icons.AutoMirrored.Filled.List),
    EMIS("emis", R.string.nav_emis, Icons.Filled.DateRange),
    ANALYSIS("analysis", R.string.nav_analysis, SpendwiseGlyphs.analysis),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings);

    companion object {
        fun fromRoute(route: String?) = entries.firstOrNull { it.route == route } ?: HOME
    }
}

private const val ACCOUNT_ACCESS_ROUTE = "account-access"
private const val NOTIFICATIONS_ROUTE = "notifications"
private const val SPLASH_TAG = "spendwise-splash"
@Suppress("SpellCheckingInspection")
private const val NAV_RAIL_TAG = "spendwise-nav-rail"
@Suppress("SpellCheckingInspection")
private const val DRAWER_TAG = "spendwise-drawer"

@Composable
fun SpendwiseApp(
    viewModel: SpendwiseViewModel = hiltViewModel(),
    openNotificationsTrigger: Int = 0,
    openAddEntryTrigger: Int = 0,
    openAnalysisTrigger: Int = 0,
    openEmisTrigger: Int = 0,
    sharedImportUri: String? = null,
    onSharedImportConsumed: () -> Unit = {},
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
                Lifecycle.Event.ON_STOP -> viewModel.onIntent(SpendwiseIntent.AppLockBackgrounded)
                Lifecycle.Event.ON_START -> viewModel.onIntent(SpendwiseIntent.AppLockResumed)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    SpendwiseTheme(mode = uiState.themeMode) {
        val themeTag = if (uiState.themeMode.usesDarkColors(isSystemInDarkTheme())) {
            "app-theme-dark"
        } else {
            "app-theme-light"
        }

        SpendwiseLiquidBackdrop {
            when (val session = uiState.authSessionState) {
                AuthSessionState.Loading -> SpendwiseSplashScreen(
                    themeTag = themeTag,
                    currencySymbol = uiState.currencyPreferences.currency.symbol
                )
                AuthSessionState.SignedOut -> SpendwiseAuthGate(
                    themeTag = themeTag
                )
                is AuthSessionState.SignedIn -> {
                    SpendwiseScaffold(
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
                            onUnlocked = { viewModel.onIntent(SpendwiseIntent.AppLockUnlocked) },
                            canResetWithPassword = session.account.hasPassword,
                            onResetWithPassword = viewModel::resetAppLockWithPassword,
                        )
                    }
                }
            }
            SpendwiseToastHost(bottomOffset = toastBottomOffset)
        }
    }
}

@Composable
private fun SpendwiseSplashScreen(
    themeTag: String,
    currencySymbol: String = "₹"
) {
    val isDark = isSpendwiseDarkSurface()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag(themeTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.testTag(SPLASH_TAG),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.splashLogo)
                    .shadow(SpendwiseDimensions.navElevation, SpendwiseShapes.splashLogo)
                    .clip(SpendwiseShapes.splashLogo)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                            )
                        )
                    )
                    .background(spendwiseGlassSheen(isDark = isDark))
                    .border(
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(isDark = isDark),
                        SpendwiseShapes.splashLogo
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currencySymbol,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.height(SpendwiseSpacing.xs))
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
            Spacer(modifier = Modifier.height(SpendwiseSpacing.md))
            CircularProgressIndicator(
                modifier = Modifier.size(SpendwiseDimensions.iconLg),
                strokeWidth = SpendwiseDimensions.strokeWidth,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SpendwiseAuthGate(
    themeTag: String
) {
    val accountViewModel: AccountAccessViewModel = hiltViewModel(key = "auth-gate")
    LaunchedEffect(accountViewModel) {
        accountViewModel.observeSession()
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
private fun SpendwiseScaffold(
    account: UserAccount,
    uiState: SpendwiseUiState,
    viewModel: SpendwiseViewModel,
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
    val showBottomBar = (currentRoute != ACCOUNT_ACCESS_ROUTE) && (currentRoute != NOTIFICATIONS_ROUTE)
    val selectedDestination = SpendwiseDestination.fromRoute(currentRoute)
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
            navController.navigateTo(SpendwiseDestination.ENTRIES)
        }
    }

    LaunchedEffect(openAnalysisTrigger) {
        if (openAnalysisTrigger > handledAnalysisTrigger) {
            handledAnalysisTrigger = openAnalysisTrigger
            navController.navigateTo(SpendwiseDestination.ANALYSIS)
        }
    }

    LaunchedEffect(openEmisTrigger) {
        if (openEmisTrigger > handledEmisTrigger) {
            handledEmisTrigger = openEmisTrigger
            navController.navigateTo(SpendwiseDestination.EMIS)
        }
    }

    LaunchedEffect(sharedImportUri) {
        if (!sharedImportUri.isNullOrBlank()) {
            pendingSharedUri = sharedImportUri
            onSharedImportConsumed()
            navController.navigateTo(SpendwiseDestination.ENTRIES)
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
            SpendwiseDrawerSheet(
                account = account,
                selected = selectedDestination,
                isAccountRoute = currentRoute == ACCOUNT_ACCESS_ROUTE,
                isNotificationsRoute = currentRoute == NOTIFICATIONS_ROUTE,
                currencySymbol = uiState.currencyPreferences.currency.symbol,
                currencyBadge = "${uiState.currencyPreferences.currency.code} ${uiState.currencyPreferences.currency.symbol}",
                onNavigate = { destination ->
                    coroutineScope.launch { drawerState.close() }
                    navController.navigateTo(destination)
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
                                SpendwiseDestination.entries.forEach { destination ->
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
                            SpendwiseNavHost(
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
                                    navController.navigateTo(SpendwiseDestination.ENTRIES)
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
                        SpendwiseNavHost(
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
                                navController.navigateTo(SpendwiseDestination.ENTRIES)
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
                            SpendwiseBottomNavigation(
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
private fun SpendwiseDrawerSheet(
    account: UserAccount,
    selected: SpendwiseDestination,
    isAccountRoute: Boolean,
    isNotificationsRoute: Boolean,
    currencySymbol: String,
    currencyBadge: String,
    onNavigate: (SpendwiseDestination) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAccount: () -> Unit,
    onClose: () -> Unit
) {
    val isDark = isSpendwiseDarkSurface()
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
    val headerBorder = spendwiseGlassBorder(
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
            .width(SpendwiseDimensions.drawerWidth)
            .border(
                SpendwiseDimensions.hairline,
                spendwiseGlassBorder(isDark = isDark),
                RectangleShape
            )
            .testTag(DRAWER_TAG),
        drawerContainerColor = MaterialTheme.colorScheme.surface.copy(
            alpha = if (isDark) SpendwiseGlassDefaults.drawerDarkAlpha else SpendwiseGlassDefaults.drawerLightAlpha
        ),
        drawerContentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .background(spendwiseGlassSheen(isDark = isDark))
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SpendwiseSpacing.md, vertical = SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = SpendwiseSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.sectionIconBadge)
                        .clip(SpendwiseShapes.badge)
                        .background(Brush.linearGradient(headerGradient))
                        .background(spendwiseGlassSheen(isDark = isDark))
                        .border(SpendwiseDimensions.hairline, headerBorder, SpendwiseShapes.badge),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = currencySymbol,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) MaterialTheme.colorScheme.onBackground else Color.White
                    )
                }
                Text(
                    text = stringResource(R.string.app_name),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                SpendwiseGlassIconButton(
                    onClick = onClose,
                    icon = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(SpendwiseDimensions.navIconUnselected)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(SpendwiseShapes.card)
                    .background(Brush.linearGradient(headerGradient))
                    .background(spendwiseGlassSheen(isDark = isDark))
                    .border(SpendwiseDimensions.hairline, headerBorder, SpendwiseShapes.card)
                    .clickable(role = Role.Button, onClick = onOpenAccount)
                    .padding(SpendwiseSpacing.md)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
                ) {
                    Box(
                        modifier = Modifier
                            .size(SpendwiseDimensions.buttonHeight)
                            .clip(CircleShape)
                            .background(headerOverlay)
                            .border(
                                SpendwiseDimensions.strokeWidth,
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
                        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
                                SpendwiseDimensions.hairline,
                                headerContent.copy(alpha = 0.16f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = SpendwiseSpacing.xs,
                                    vertical = 2.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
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
                        modifier = Modifier.size(SpendwiseDimensions.iconMd)
                    )
                }
            }

            Spacer(modifier = Modifier.height(SpendwiseSpacing.xs))

            Text(
                text = stringResource(R.string.drawer_section_navigation).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                modifier = Modifier.padding(
                    horizontal = SpendwiseSpacing.xs,
                    vertical = SpendwiseSpacing.xxs
                )
            )

            SpendwiseDestination.entries.forEach { destination ->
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
                modifier = Modifier.padding(vertical = SpendwiseSpacing.xs),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            )

            Text(
                text = stringResource(R.string.drawer_section_account).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
                modifier = Modifier.padding(
                    horizontal = SpendwiseSpacing.xs,
                    vertical = SpendwiseSpacing.xxs
                )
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
                    .clip(SpendwiseShapes.compact)
                    .background(spendwiseGlassSurfaceBrush(isDark = isDark))
                    .border(
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(isDark = isDark),
                        SpendwiseShapes.compact
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SpendwiseSpacing.sm, vertical = SpendwiseSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = SpendwiseGlyphs.shieldLock,
                            contentDescription = null,
                            tint = colorResource(
                                if (isDark) R.color.income_dark else R.color.income_light
                            ),
                            modifier = Modifier.size(SpendwiseDimensions.iconXxs)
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
                        shape = SpendwiseShapes.badge,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(
                            alpha = if (isDark) 0.70f else 0.85f
                        ),
                        border = BorderStroke(
                            SpendwiseDimensions.hairline,
                            spendwiseGlassBorder(
                                isDark = isDark,
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    ) {
                        Text(
                            text = currencyBadge,
                            modifier = Modifier.padding(
                                horizontal = SpendwiseSpacing.xs,
                                vertical = SpendwiseSpacing.xxs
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
    val isDark = isSpendwiseDarkSurface()
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.48f else 0.68f)
    } else {
        Color.Transparent
    }
    val borderStroke = if (selected) {
        BorderStroke(
            SpendwiseDimensions.hairline,
            spendwiseGlassBorder(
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
            .defaultMinSize(minHeight = SpendwiseDimensions.buttonHeight)
            .semantics { this.selected = selected },
        shape = SpendwiseShapes.compact,
        color = containerColor,
        border = borderStroke
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendwiseSpacing.xs, vertical = SpendwiseSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(SpendwiseDimensions.iconLg)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            } else {
                Spacer(modifier = Modifier.width(3.dp))
            }
            Box(
                modifier = Modifier
                    .size(SpendwiseDimensions.navIconUnselected)
                    .clip(SpendwiseShapes.badge)
                    .background(iconBadgeColor)
                    .border(
                        SpendwiseDimensions.hairline,
                        spendwiseGlassBorder(
                            isDark = isDark,
                            accentColor = if (selected) MaterialTheme.colorScheme.primary else null
                        ),
                        SpendwiseShapes.badge
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(SpendwiseDimensions.iconMd)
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
                    modifier = Modifier.size(SpendwiseDimensions.iconMd)
                )
            }
        }
    }
}

@Composable
private fun SpendwiseNavHost(
    navController: NavHostController,
    account: UserAccount,
    uiState: SpendwiseUiState,
    viewModel: SpendwiseViewModel,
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
        startDestination = SpendwiseDestination.HOME.route,
        modifier = modifier.fillMaxSize(),
        enterTransition = {
            if (targetState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                targetState.destination.route == NOTIFICATIONS_ROUTE
            ) {
                slideInHorizontally(animationSpec = tween(260)) { it } + fadeIn(tween(220))
            } else {
                fadeIn(animationSpec = tween(180))
            }
        },
        exitTransition = {
            if (targetState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                targetState.destination.route == NOTIFICATIONS_ROUTE
            ) {
                fadeOut(animationSpec = tween(220))
            } else {
                fadeOut(animationSpec = tween(150))
            }
        },
        popEnterTransition = {
            if (initialState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                initialState.destination.route == NOTIFICATIONS_ROUTE
            ) {
                fadeIn(animationSpec = tween(220))
            } else {
                fadeIn(animationSpec = tween(180))
            }
        },
        popExitTransition = {
            if (initialState.destination.route == ACCOUNT_ACCESS_ROUTE ||
                initialState.destination.route == NOTIFICATIONS_ROUTE
            ) {
                slideOutHorizontally(animationSpec = tween(240)) { it } + fadeOut(tween(200))
            } else {
                fadeOut(animationSpec = tween(150))
            }
        }
    ) {
        composable(SpendwiseDestination.HOME.route) {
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
                        viewModel.onIntent(SpendwiseIntent.QuickActionRequested(titleRes))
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
        composable(SpendwiseDestination.ENTRIES.route) {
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
        composable(SpendwiseDestination.EMIS.route) {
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
        composable(SpendwiseDestination.ANALYSIS.route) {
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
                        viewModel.onIntent(SpendwiseIntent.BudgetPreferencesUpdated(preferences))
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
        composable(SpendwiseDestination.SETTINGS.route) {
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
                        viewModel.onIntent(SpendwiseIntent.ThemeSelected(mode))
                    },
                    currencyPreferences = uiState.currencyPreferences,
                    onCurrencyPreferencesChange = { preferences ->
                        viewModel.onIntent(SpendwiseIntent.CurrencyPreferencesUpdated(preferences))
                    },
                    isRefreshingRates = uiState.isRefreshingRates,
                    onRefreshRates = {
                        viewModel.onIntent(SpendwiseIntent.RefreshExchangeRates)
                    },
                    appLockPreferences = uiState.appLockPreferences,
                    onAppLockPreferencesChange = { preferences ->
                        viewModel.onIntent(SpendwiseIntent.AppLockPreferencesUpdated(preferences))
                    },
                    categoryPreferences = uiState.categoryPreferences,
                    onCategoryPreferencesChange = { preferences ->
                        viewModel.onIntent(SpendwiseIntent.CategoryPreferencesUpdated(preferences))
                    },
                    paymentMethodPreferences = uiState.paymentMethodPreferences,
                    onPaymentMethodPreferencesChange = { preferences ->
                        viewModel.onIntent(SpendwiseIntent.PaymentMethodPreferencesUpdated(preferences))
                    },
                    notificationPreferences = uiState.notificationPreferences,
                    onNotificationPreferencesChange = { preferences ->
                        viewModel.onIntent(SpendwiseIntent.NotificationPreferencesUpdated(preferences))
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
            SpendwiseLiquidBackdrop {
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
            SpendwiseLiquidBackdrop {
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
    }
}

@Composable
private fun SpendwiseBottomNavigation(
    selected: SpendwiseDestination,
    onSelect: (SpendwiseDestination) -> Unit,
    onHeightChanged: (Dp) -> Unit = {}
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isDark = isSpendwiseDarkSurface()
    val dockFill = spendwiseGlassSurfaceBrush(
        isDark = isDark,
        topAlpha = if (isDark) SpendwiseGlassDefaults.dockDarkTopAlpha else SpendwiseGlassDefaults.dockLightTopAlpha,
        bottomAlpha = if (isDark) SpendwiseGlassDefaults.dockDarkBottomAlpha else SpendwiseGlassDefaults.dockLightBottomAlpha
    )
    val dockBorder = spendwiseGlassBorder(isDark = isDark)
    val selectedIndex = SpendwiseDestination.entries.indexOf(selected).coerceAtLeast(0)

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpendwiseSpacing.md, vertical = SpendwiseSpacing.xs)
                .shadow(SpendwiseDimensions.navElevation, SpendwiseShapes.navigation)
                .clip(SpendwiseShapes.navigation)
                .background(dockFill)
                .background(spendwiseGlassSheen(isDark = isDark))
                .border(SpendwiseDimensions.hairline, dockBorder, SpendwiseShapes.navigation)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SpendwiseSpacing.xs, vertical = SpendwiseSpacing.xs)
            ) {
                val tabWidth = maxWidth / SpendwiseDestination.entries.size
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
                        .height(54.dp)
                        .padding(horizontal = 3.dp)
                        .clip(SpendwiseShapes.navigation)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.16f),
                                    MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.12f else 0.08f)
                                )
                            )
                        )
                        .border(
                            SpendwiseDimensions.hairline,
                            spendwiseGlassBorder(
                                isDark = isDark,
                                accentColor = MaterialTheme.colorScheme.primary
                            ),
                            SpendwiseShapes.navigation
                        )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SpendwiseDestination.entries.forEach { destination ->
                        val isSelected = selected == destination
                        val contentTint by animateColorAsState(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.secondary,
                            animationSpec = tween(durationMillis = 180),
                            label = "liquid-navigation-tint"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(SpendwiseShapes.navigation)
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
                                modifier = Modifier.size(SpendwiseDimensions.iconMd),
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

private fun NavHostController.navigateTo(destination: SpendwiseDestination) {
    navigate(destination.route) {
        popUpTo(SpendwiseDestination.HOME.route) {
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
