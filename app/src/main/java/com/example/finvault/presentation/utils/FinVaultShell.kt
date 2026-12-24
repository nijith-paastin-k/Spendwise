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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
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
import com.example.finvault.R
import com.example.finvault.domain.model.AppLockPreferences
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.domain.model.BudgetPreferences
import com.example.finvault.domain.model.CategoryPreferences
import com.example.finvault.domain.model.CurrencyPreferences
import com.example.finvault.domain.model.NotificationPreferences
import com.example.finvault.domain.model.PaymentMethodPreferences
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.presentation.screens.AccountAccessEffect
import com.example.finvault.presentation.screens.AccountAccessIntent
import com.example.finvault.presentation.screens.AccountAccessScreen
import com.example.finvault.presentation.screens.AnalysisScreen
import com.example.finvault.presentation.screens.DocumentVaultScreen
import com.example.finvault.presentation.screens.EmiEffect
import com.example.finvault.presentation.screens.EmiIntent
import com.example.finvault.presentation.screens.EmiScreen
import com.example.finvault.presentation.screens.EntriesIntent
import com.example.finvault.presentation.screens.EntriesScreen
import com.example.finvault.presentation.screens.HomeScreen
import com.example.finvault.presentation.screens.NotificationsScreen
import com.example.finvault.presentation.screens.SettingsScreen
import com.example.finvault.presentation.viewmodel.AccountAccessViewModel
import com.example.finvault.presentation.viewmodel.AnalysisViewModel
import com.example.finvault.presentation.viewmodel.DocumentVaultViewModel
import com.example.finvault.presentation.viewmodel.EmiViewModel
import com.example.finvault.presentation.viewmodel.EntriesViewModel
import com.example.finvault.presentation.viewmodel.FinVaultViewModel
import com.example.finvault.presentation.viewmodel.HomeViewModel
import com.example.finvault.presentation.viewmodel.NotificationsViewModel
import com.example.finvault.presentation.viewmodel.WalletsViewModel
import kotlinx.coroutines.launch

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
private const val NAV_RAIL_TAG = "finvault-nav-rail"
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
    val resources = LocalResources.current
    val accountViewModel: AccountAccessViewModel = hiltViewModel(key = "auth-gate")
    LaunchedEffect(accountViewModel) {
        accountViewModel.observeSession()
    }
    LaunchedEffect(accountViewModel, context, resources) {
        accountViewModel.effects.collect { effect ->
            when (effect) {
                is AccountAccessEffect.ShowDevOtpNotification -> {
                    FinVaultSystemNotifier.postDevPasswordResetNotification(
                        context = context,
                        title = resources.getString(R.string.auth_dev_otp_notification_title),
                        body = resources.getString(R.string.auth_dev_otp_notification_body, effect.code)
                    )
                }
                is AccountAccessEffect.ShowDevResetLinkNotification -> {
                    FinVaultSystemNotifier.postDevPasswordResetNotification(
                        context = context,
                        title = resources.getString(R.string.auth_dev_link_notification_title),
                        body = resources.getString(R.string.auth_dev_link_notification_body),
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
            alpha = if (isDark) FinVaultGlassDefaults.DRAWER_DARK_ALPHA else FinVaultGlassDefaults.DRAWER_LIGHT_ALPHA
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
                        .offset { IntOffset(x = pillOffset.roundToPx(), y = 0) }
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
