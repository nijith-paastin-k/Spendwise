package com.example.spendwise.ui.account

import android.content.Context
import android.content.ContextWrapper
import com.example.spendwise.core.logging.AppLog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.spendwise.R
import com.example.spendwise.core.format.SpendwiseDateFormatter
import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.AuthProvider
import com.example.spendwise.domain.auth.UserAccount
import com.example.spendwise.ui.designsystem.SpendwiseCard
import com.example.spendwise.ui.theme.SpendwiseDimensions
import com.example.spendwise.ui.theme.SpendwiseShapes
import com.example.spendwise.ui.theme.SpendwiseSpacing
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.FacebookSdk
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private const val TAG = "ACCOUNT ACCESS SCREEN"

private val GOOGLE_IDENTITY_SCOPES = listOf(
    Scope("openid"),
    Scope("email"),
    Scope("profile")
)

private val GENDER_OPTIONS = listOf(
    R.string.auth_gender_male,
    R.string.auth_gender_female,
    R.string.auth_gender_other,
    R.string.auth_gender_prefer_not
)

private enum class IdentityTab(val labelRes: Int) {
    EMAIL(R.string.auth_identity_email),
    MOBILE(R.string.auth_identity_mobile),
    USERNAME(R.string.auth_identity_username)
}

private enum class CredentialTab(val labelRes: Int) {
    PASSWORD(R.string.auth_cred_password),
    PIN(R.string.auth_cred_pin),
    OTP(R.string.auth_cred_otp)
}

@Composable
fun AccountAccessScreen(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current

    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val data = result.data
        AppLog.d(TAG, "AccountAccessScreen :: resultCode=${result.resultCode}, hasData=${data != null}")
        if (data == null) {
            onIntent(AccountAccessIntent.GoogleAuthCancelled)
            return@rememberLauncherForActivityResult
        }
        try {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (!token.isNullOrBlank()) {
                onIntent(AccountAccessIntent.GoogleAuthorized(token))
            } else {
                onIntent(AccountAccessIntent.GoogleAuthError(AuthError.GoogleSignInFailed))
            }
        } catch (exception: Exception) {
            AppLog.e(TAG, "AccountAccessScreen :: getAuthorizationResultFromIntent failed", exception)
            onIntent(mapGoogleAuthException(exception))
        }
    }

    fun startGoogleSignIn() {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(GOOGLE_IDENTITY_SCOPES)
            .build()
        Identity.getAuthorizationClient(context)
            .authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    val pendingIntent = result.pendingIntent
                    if (pendingIntent != null) {
                        googleAuthLauncher.launch(
                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        )
                    } else {
                        onIntent(AccountAccessIntent.GoogleAuthError(AuthError.GoogleSignInFailed))
                    }
                } else {
                    val token = result.accessToken
                    if (!token.isNullOrBlank()) {
                        onIntent(AccountAccessIntent.GoogleAuthorized(token))
                    } else {
                        onIntent(AccountAccessIntent.GoogleAuthError(AuthError.GoogleSignInFailed))
                    }
                }
            }
            .addOnFailureListener { exception ->
                AppLog.e(TAG, "startGoogleSignIn :: authorize() failed", exception)
                onIntent(mapGoogleAuthException(exception))
            }
    }

    val isFacebookConfigured = remember(context) { isFacebookLoginConfigured(context) }
    val facebookCallbackManager = remember { CallbackManager.Factory.create() }

    DisposableEffect(isFacebookConfigured, facebookCallbackManager) {
        if (isFacebookConfigured) {
            runCatching {
                if (!FacebookSdk.isInitialized()) {
                    FacebookSdk.fullyInitialize()
                }
                LoginManager.getInstance().registerCallback(
                    facebookCallbackManager,
                    object : FacebookCallback<LoginResult> {
                        override fun onSuccess(result: LoginResult) {
                            val token = result.accessToken.token
                            if (token.isNotBlank()) {
                                onIntent(AccountAccessIntent.FacebookAuthorized(token))
                            } else {
                                onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookSignInFailed))
                            }
                        }

                        override fun onCancel() {
                            onIntent(AccountAccessIntent.FacebookAuthCancelled)
                        }

                        override fun onError(error: FacebookException) {
                            AppLog.e(TAG, "facebookCallback :: Login failed", error)
                            onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookSignInFailed))
                        }
                    }
                )
            }.onFailure { exception ->
                AppLog.e(TAG, "facebookCallback :: Initialization failed", exception)
            }
        }
        onDispose {
            if (isFacebookConfigured && FacebookSdk.isInitialized()) {
                runCatching {
                    LoginManager.getInstance().unregisterCallback(facebookCallbackManager)
                }
            }
        }
    }

    fun startFacebookSignIn() {
        if (!isFacebookConfigured) {
            AppLog.w(TAG, "startFacebookSignIn :: Missing Meta App ID or Client Token in local.properties")
            onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookNotConfigured))
            return
        }
        val owner = context.findActivityResultRegistryOwner()
        if (owner == null) {
            AppLog.e(TAG, "startFacebookSignIn :: Unable to locate ActivityResultRegistryOwner")
            onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookSignInFailed))
            return
        }
        runCatching {
            if (!FacebookSdk.isInitialized()) {
                FacebookSdk.fullyInitialize()
            }
            LoginManager.getInstance().logInWithReadPermissions(
                owner,
                facebookCallbackManager,
                FACEBOOK_PERMISSIONS
            )
        }.onFailure { exception ->
            AppLog.e(TAG, "startFacebookSignIn :: Failed to launch Facebook login", exception)
            onIntent(AccountAccessIntent.FacebookAuthError(AuthError.FacebookSignInFailed))
        }
    }

    val signedInAccount = state.currentAccount

    LazyColumn(
        contentPadding = PaddingValues(
            start = SpendwiseSpacing.screen,
            end = SpendwiseSpacing.screen,
            top = SpendwiseSpacing.md,
            bottom = SpendwiseSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
    ) {
        if (onBack != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                    Text(
                        text = stringResource(R.string.account_access_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }

        if (signedInAccount != null) {
            item {
                SignedInAccountSection(
                    account = signedInAccount,
                    isBusy = state.isBusy,
                    statusMessageRes = state.statusMessageRes,
                    onLogout = {
                        if (signedInAccount.provider == AuthProvider.FACEBOOK && FacebookSdk.isInitialized()) {
                            runCatching { LoginManager.getInstance().logOut() }
                        }
                        onIntent(AccountAccessIntent.LogoutRequested)
                    }
                )
            }
        } else {
            item {
                AuthBrandHeader(mode = state.mode)
            }

            item {
                AuthModeSegmentedControl(
                    selectedMode = state.mode,
                    onSelect = { onIntent(AccountAccessIntent.ModeSelected(it)) }
                )
            }

            state.statusMessageRes?.let { statusRes ->
                item {
                    StatusCallout(
                        message = stringResource(statusRes),
                        isError = false
                    )
                }
            }

            state.error?.let { error ->
                item {
                    StatusCallout(
                        message = stringResource(authErrorMessageRes(error)),
                        isError = true
                    )
                }
            }

            if (state.mode == AccountAccessMode.LOGIN) {
                item {
                    LoginCard(
                        state = state,
                        onIntent = onIntent
                    )
                }
                item {
                    OrDivider(text = stringResource(R.string.auth_or_continue_with))
                }
                item {
                    SocialProvidersSection(
                        enabled = !state.isBusy,
                        onGoogleClick = { startGoogleSignIn() },
                        onOtherClick = { method ->
                            if (method == LoginMethod.FACEBOOK) {
                                startFacebookSignIn()
                            } else {
                                onIntent(AccountAccessIntent.LoginMethodSelected(method))
                            }
                        }
                    )
                }
            } else {
                item {
                    RegistrationPersonalCard(
                        state = state,
                        onIntent = onIntent
                    )
                }
                item {
                    RegistrationSecurityCard(
                        state = state,
                        onIntent = onIntent
                    )
                }
                item {
                    RegistrationAddressCard(
                        state = state,
                        onIntent = onIntent
                    )
                }
                item {
                    PrimaryAuthButton(
                        text = stringResource(
                            if (state.isBusy) R.string.auth_working
                            else R.string.auth_create_account
                        ),
                        isBusy = state.isBusy,
                        onClick = { onIntent(AccountAccessIntent.SubmitRequested) }
                    )
                }
            }

            item {
                SecurityFooter()
            }
        }
    }

    if (state.showNotConfiguredMessage) {
        AlertDialog(
            onDismissRequest = { onIntent(AccountAccessIntent.NoticeDismissed) },
            title = { Text(stringResource(R.string.auth_not_configured_title)) },
            text = { Text(stringResource(R.string.auth_not_configured_message)) },
            confirmButton = {
                TextButton(onClick = { onIntent(AccountAccessIntent.NoticeDismissed) }) {
                    Text(stringResource(R.string.close))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.secondary
        )
    }
}

@Composable
private fun AuthBrandHeader(mode: AccountAccessMode) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SpendwiseSpacing.sm, bottom = SpendwiseSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(SpendwiseDimensions.brandLogo)
                .clip(SpendwiseShapes.brandLogo)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                        )
                    )
                )
                .border(
                    SpendwiseDimensions.hairline,
                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f),
                    SpendwiseShapes.brandLogo
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "₹",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Spacer(modifier = Modifier.height(SpendwiseSpacing.xxs))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(
                if (mode == AccountAccessMode.LOGIN) R.string.auth_welcome_title
                else R.string.auth_register_title
            ),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(
                if (mode == AccountAccessMode.LOGIN) R.string.auth_welcome_subtitle
                else R.string.auth_register_subtitle
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AuthModeSegmentedControl(
    selectedMode: AccountAccessMode,
    onSelect: (AccountAccessMode) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SpendwiseShapes.input,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(SpendwiseDimensions.hairline, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)
        ) {
            AccountAccessMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val containerColor by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else Color.Transparent,
                    label = "auth-mode-bg"
                )
                val contentColor by animateColorAsState(
                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "auth-mode-fg"
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(SpendwiseDimensions.segmentedItemHeight)
                        .clip(SpendwiseShapes.compact)
                        .clickable { onSelect(mode) },
                    shape = SpendwiseShapes.compact,
                    color = containerColor
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(
                                if (mode == AccountAccessMode.LOGIN) R.string.auth_login
                                else R.string.auth_register
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val activeMethod = state.selectedLoginMethod ?: LoginMethod.EMAIL_PASSWORD
    val [selectedIdentity, selectedCredential] = splitLoginMethod(activeMethod)

    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)) {
                Text(
                    text = stringResource(R.string.auth_login_methods),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
                ) {
                    IdentityTab.entries.forEach { tab ->
                        val isSelected = tab == selectedIdentity
                        CompactOptionPill(
                            text = stringResource(tab.labelRes),
                            selected = isSelected,
                            onClick = {
                                onIntent(
                                    AccountAccessIntent.LoginMethodSelected(
                                        combineLoginMethod(tab, selectedCredential)
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
                ) {
                    CredentialTab.entries.forEach { tab ->
                        val isSelected = tab == selectedCredential
                        CompactOptionPill(
                            text = stringResource(tab.labelRes),
                            selected = isSelected,
                            onClick = {
                                onIntent(
                                    AccountAccessIntent.LoginMethodSelected(
                                        combineLoginMethod(selectedIdentity, tab)
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

            Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
                loginFields(activeMethod).forEach { field ->
                    AuthInput(field, state, onIntent)
                }
                if (selectedCredential == CredentialTab.OTP) {
                    Text(
                        text = stringResource(R.string.auth_data_not_saved),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            PrimaryAuthButton(
                text = stringResource(
                    if (state.isBusy) R.string.auth_working
                    else R.string.auth_login
                ),
                isBusy = state.isBusy,
                onClick = { onIntent(AccountAccessIntent.SubmitRequested) }
            )
        }
    }
}

@Composable
private fun RegistrationPersonalCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            CardSectionHeader(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.auth_personal_details)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    AuthInput(AuthField.FIRST_NAME, state, onIntent, showLeadingIcon = false)
                }
                Box(modifier = Modifier.weight(1f)) {
                    AuthInput(AuthField.LAST_NAME, state, onIntent, showLeadingIcon = false)
                }
            }
            if (state.fullName.isNotBlank()) {
                Text(
                    text = "${stringResource(R.string.auth_full_name)}: ${state.fullName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = SpendwiseSpacing.xxs)
                )
            }
            DateOfBirthCalendarField(
                value = state.fields[AuthField.DATE_OF_BIRTH].orEmpty(),
                onDateSelected = { formatted ->
                    onIntent(AccountAccessIntent.FieldChanged(AuthField.DATE_OF_BIRTH, formatted))
                }
            )
            GenderRadioGroup(
                selectedGender = state.fields[AuthField.GENDER].orEmpty(),
                onGenderSelected = { gender ->
                    onIntent(AccountAccessIntent.FieldChanged(AuthField.GENDER, gender))
                }
            )
        }
    }
}

@Composable
private fun RegistrationSecurityCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            CardSectionHeader(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.auth_account_security)
            )
            AuthInput(AuthField.EMAIL_ADDRESS, state, onIntent)
            AuthInput(AuthField.MOBILE_NUMBER, state, onIntent)
            AuthInput(AuthField.USERNAME, state, onIntent)
            AuthInput(AuthField.PASSWORD, state, onIntent)
            AuthInput(AuthField.CONFIRM_PASSWORD, state, onIntent)
            AuthInput(
                AuthField.PIN,
                state,
                onIntent,
                labelResOverride = R.string.auth_pin_optional
            )
        }
    }
}

@Composable
private fun RegistrationAddressCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpendwiseSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
        ) {
            CardSectionHeader(
                icon = Icons.Filled.Place,
                title = stringResource(R.string.auth_addresses_optional)
            )
            AuthInput(AuthField.RESIDENTIAL_ADDRESS, state, onIntent, showLeadingIcon = false)
            AuthInput(AuthField.PERMANENT_ADDRESS, state, onIntent, showLeadingIcon = false)
        }
    }
}

@Composable
private fun SocialProvidersSection(
    enabled: Boolean,
    onGoogleClick: () -> Unit,
    onOtherClick: (LoginMethod) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)) {
        OutlinedButton(
            onClick = onGoogleClick,
            enabled = enabled,
            shape = SpendwiseShapes.input,
            border = BorderStroke(SpendwiseDimensions.hairline, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendwiseDimensions.authSecondaryButtonHeight)
        ) {
            Icon(
                imageVector = Icons.Filled.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(SpendwiseDimensions.iconMd),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
            Text(
                text = stringResource(R.string.login_google),
                style = MaterialTheme.typography.labelLarge
            )
        }
        val extraMethods = listOf(
            LoginMethod.FINGERPRINT,
            LoginMethod.FACEBOOK,
            LoginMethod.X,
            LoginMethod.MICROSOFT,
            LoginMethod.GITHUB
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            extraMethods.take(3).forEach { method ->
                ProviderChipButton(
                    label = stringResource(method.labelRes),
                    enabled = enabled,
                    onClick = { onOtherClick(method) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
        ) {
            extraMethods.drop(3).forEach { method ->
                ProviderChipButton(
                    label = stringResource(method.labelRes),
                    enabled = enabled,
                    onClick = { onOtherClick(method) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ProviderChipButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(SpendwiseDimensions.providerChipHeight)
            .clip(SpendwiseShapes.compact)
            .clickable(enabled = enabled, onClick = onClick),
        shape = SpendwiseShapes.compact,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(SpendwiseDimensions.hairline, MaterialTheme.colorScheme.outline)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = SpendwiseSpacing.xs),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactOptionPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        label = "option-pill-bg"
    )
    val borderColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline,
        label = "option-pill-border"
    )
    val textColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "option-pill-fg"
    )
    Surface(
        modifier = modifier
            .height(SpendwiseDimensions.chipHeight)
            .clip(SpendwiseShapes.compact)
            .clickable(onClick = onClick),
        shape = SpendwiseShapes.compact,
        color = bgColor,
        border = BorderStroke(SpendwiseDimensions.hairline, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PrimaryAuthButton(
    text: String,
    isBusy: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        shape = SpendwiseShapes.input,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(SpendwiseDimensions.authPrimaryButtonHeight)
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = SpendwiseSpacing.xs)
                    .size(SpendwiseDimensions.iconMd),
                strokeWidth = SpendwiseDimensions.strokeWidth,
                color = MaterialTheme.colorScheme.onPrimary
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CardSectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(SpendwiseDimensions.sectionIconBadge)
                .clip(SpendwiseShapes.badge)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(SpendwiseDimensions.iconSm),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun OrDivider(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = SpendwiseSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun StatusCallout(
    message: String,
    isError: Boolean
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SpendwiseShapes.compact,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(SpendwiseDimensions.hairline, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            modifier = Modifier.padding(
                horizontal = SpendwiseSpacing.md,
                vertical = SpendwiseSpacing.sm
            )
        )
    }
}

@Composable
private fun SecurityFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SpendwiseSpacing.xs, bottom = SpendwiseSpacing.sm),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            modifier = Modifier.size(SpendwiseDimensions.iconXxs),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(modifier = Modifier.width(SpendwiseSpacing.xs))
        Text(
            text = stringResource(R.string.auth_security_footer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DateOfBirthCalendarField(
    value: String,
    onDateSelected: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) {
                showPicker = true
            }
        }
    }

    OutlinedTextField(
        value = SpendwiseDateFormatter.formatDob(value),
        onValueChange = {},
        readOnly = true,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dob-picker-field"),
        shape = SpendwiseShapes.input,
        label = { Text(stringResource(R.string.auth_date_of_birth)) },
        placeholder = { Text(stringResource(R.string.auth_select_dob_hint)) },
        singleLine = true,
        colors = authTextFieldColors(),
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = null,
                modifier = Modifier.size(SpendwiseDimensions.iconMd),
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            TextButton(onClick = { showPicker = true }) {
                Text(
                    text = if (value.isBlank()) "Pick" else "Edit",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    )

    if (showPicker) {
        val initialMillis = remember(value) { parseDobMillis(value) }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(formatDobMillis(millis))
                        }
                        showPicker = false
                    },
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text(stringResource(R.string.auth_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.cancel_action))
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                title = {
                    Text(
                        text = stringResource(R.string.auth_dob_picker_title),
                        modifier = Modifier.padding(
                            start = SpendwiseSpacing.lg,
                            top = SpendwiseSpacing.md
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun GenderRadioGroup(
    selectedGender: String,
    onGenderSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
    ) {
        Text(
            text = stringResource(R.string.auth_gender),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        GENDER_OPTIONS.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
            ) {
                pair.forEach { optionRes ->
                    val optionLabel = stringResource(optionRes)
                    val isSelected = selectedGender.equals(optionLabel, ignoreCase = true)
                    val bgColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        label = "gender-bg"
                    )
                    val borderColor by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline,
                        label = "gender-border"
                    )
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = SpendwiseDimensions.radioCardMinHeight)
                            .clip(SpendwiseShapes.input)
                            .selectable(
                                selected = isSelected,
                                onClick = { onGenderSelected(optionLabel) },
                                role = Role.RadioButton
                            ),
                        shape = SpendwiseShapes.input,
                        color = bgColor,
                        border = BorderStroke(SpendwiseDimensions.hairline, borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = SpendwiseSpacing.sm,
                                vertical = SpendwiseSpacing.xs
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xs)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(SpendwiseDimensions.iconMd)
                                    .clip(CircleShape)
                                    .border(
                                        width = SpendwiseDimensions.strokeWidth,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(SpendwiseDimensions.radioDot)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseDobMillis(value: String): Long? {
    if (value.isBlank()) return null
    val parser = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val position = ParsePosition(0)
    return parser.parse(value.trim(), position)
        ?.takeIf { position.index == value.trim().length }
        ?.time
}

private fun formatDobMillis(millis: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(millis))
}

@Composable
private fun SignedInAccountSection(
    account: UserAccount,
    isBusy: Boolean,
    statusMessageRes: Int?,
    onLogout: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)) {
        statusMessageRes?.let { statusRes ->
            StatusCallout(
                message = stringResource(statusRes),
                isError = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(SpendwiseShapes.hero)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                        )
                    )
                )
                .padding(SpendwiseSpacing.lg)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SpendwiseSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(SpendwiseDimensions.avatarLg)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = account.fullName.firstOrNull()?.uppercase() ?: "U",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.xxs)) {
                    Text(
                        text = account.fullName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = stringResource(
                            when (account.provider) {
                                AuthProvider.GOOGLE -> R.string.auth_provider_google
                                AuthProvider.FACEBOOK -> R.string.auth_provider_facebook
                                AuthProvider.LOCAL -> R.string.auth_provider_local
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f)
                    )
                }
            }
        }
        SpendwiseCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpendwiseSpacing.md),
                verticalArrangement = Arrangement.spacedBy(SpendwiseSpacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.auth_profile_details),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                ProfileDetailRow(stringResource(R.string.auth_label_email), account.email)
                ProfileDetailRow(stringResource(R.string.auth_label_mobile), account.mobileNumber)
                ProfileDetailRow(stringResource(R.string.auth_label_username), account.username)
                ProfileDetailRow(
                    stringResource(R.string.auth_label_dob),
                    SpendwiseDateFormatter.formatDob(account.dateOfBirth)
                )
                ProfileDetailRow(stringResource(R.string.auth_label_gender), account.gender)
                ProfileDetailRow(stringResource(R.string.auth_label_residential), account.residentialAddress)
                ProfileDetailRow(stringResource(R.string.auth_label_permanent), account.permanentAddress)
                if (account.provider == AuthProvider.LOCAL) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    Text(
                        text = stringResource(
                            if (account.hasPin) R.string.auth_pin_status_set
                            else R.string.auth_pin_status_not_set
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        OutlinedButton(
            onClick = onLogout,
            enabled = !isBusy,
            shape = SpendwiseShapes.input,
            border = BorderStroke(
                SpendwiseDimensions.hairline,
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendwiseDimensions.authSecondaryButtonHeight)
        ) {
            Text(
                text = stringResource(R.string.auth_logout),
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun ProfileDetailRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AuthInput(
    field: AuthField,
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit,
    labelResOverride: Int? = null,
    showLeadingIcon: Boolean = true
) {
    val value = state.fields[field].orEmpty()
    val labelRes = labelResOverride ?: field.labelRes
    val keyboardOptions = KeyboardOptions(
        keyboardType = when {
            field == AuthField.PIN || field == AuthField.OTP -> KeyboardType.NumberPassword
            field.secret -> KeyboardType.Password
            field == AuthField.MOBILE_NUMBER -> KeyboardType.Phone
            field == AuthField.EMAIL_ADDRESS -> KeyboardType.Email
            else -> KeyboardType.Text
        }
    )
    val leadingIconVector = if (showLeadingIcon) fieldIcon(field) else null
    val leadingIconContent: (@Composable () -> Unit)? = leadingIconVector?.let { icon ->
        {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(SpendwiseDimensions.iconMd),
                tint = MaterialTheme.colorScheme.secondary
            )
        }
    }

    if (field.secret) {
        val textFieldState = rememberTextFieldState(initialText = value)
        LaunchedEffect(textFieldState) {
            snapshotFlow { textFieldState.text.toString() }
                .drop(1)
                .distinctUntilChanged()
                .collect { onIntent(AccountAccessIntent.FieldChanged(field, it)) }
        }
        LaunchedEffect(value, textFieldState) {
            if (textFieldState.text.toString() != value) {
                textFieldState.setTextAndPlaceCursorAtEnd(value)
            }
        }
        OutlinedSecureTextField(
            state = textFieldState,
            modifier = Modifier.fillMaxWidth(),
            shape = SpendwiseShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = leadingIconContent,
            keyboardOptions = keyboardOptions,
            colors = authTextFieldColors()
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = { onIntent(AccountAccessIntent.FieldChanged(field, it)) },
            modifier = Modifier.fillMaxWidth(),
            shape = SpendwiseShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = leadingIconContent,
            singleLine = !field.multiline,
            minLines = if (field.multiline) 2 else 1,
            keyboardOptions = keyboardOptions,
            colors = authTextFieldColors()
        )
    }
}

@Composable
private fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.16f)
)

private fun fieldIcon(field: AuthField): ImageVector? = when (field) {
    AuthField.EMAIL_ADDRESS -> Icons.Filled.Email
    AuthField.MOBILE_NUMBER -> Icons.Filled.Phone
    AuthField.USERNAME -> Icons.Filled.Person
    AuthField.PASSWORD, AuthField.CONFIRM_PASSWORD, AuthField.PIN, AuthField.OTP -> Icons.Filled.Lock
    AuthField.DATE_OF_BIRTH -> Icons.Filled.DateRange
    AuthField.RESIDENTIAL_ADDRESS, AuthField.PERMANENT_ADDRESS -> Icons.Filled.Place
    else -> null
}

private fun splitLoginMethod(method: LoginMethod): Pair<IdentityTab, CredentialTab> = when (method) {
    LoginMethod.MOBILE_OTP -> IdentityTab.MOBILE to CredentialTab.OTP
    LoginMethod.MOBILE_PIN -> IdentityTab.MOBILE to CredentialTab.PIN
    LoginMethod.MOBILE_PASSWORD -> IdentityTab.MOBILE to CredentialTab.PASSWORD
    LoginMethod.EMAIL_OTP -> IdentityTab.EMAIL to CredentialTab.OTP
    LoginMethod.EMAIL_PIN -> IdentityTab.EMAIL to CredentialTab.PIN
    LoginMethod.EMAIL_PASSWORD -> IdentityTab.EMAIL to CredentialTab.PASSWORD
    LoginMethod.USERNAME_OTP -> IdentityTab.USERNAME to CredentialTab.OTP
    LoginMethod.USERNAME_PIN -> IdentityTab.USERNAME to CredentialTab.PIN
    LoginMethod.USERNAME_PASSWORD -> IdentityTab.USERNAME to CredentialTab.PASSWORD
    else -> IdentityTab.EMAIL to CredentialTab.PASSWORD
}

private fun combineLoginMethod(identity: IdentityTab, credential: CredentialTab): LoginMethod =
    when (identity to credential) {
        IdentityTab.MOBILE to CredentialTab.OTP -> LoginMethod.MOBILE_OTP
        IdentityTab.MOBILE to CredentialTab.PIN -> LoginMethod.MOBILE_PIN
        IdentityTab.MOBILE to CredentialTab.PASSWORD -> LoginMethod.MOBILE_PASSWORD
        IdentityTab.EMAIL to CredentialTab.OTP -> LoginMethod.EMAIL_OTP
        IdentityTab.EMAIL to CredentialTab.PIN -> LoginMethod.EMAIL_PIN
        IdentityTab.EMAIL to CredentialTab.PASSWORD -> LoginMethod.EMAIL_PASSWORD
        IdentityTab.USERNAME to CredentialTab.OTP -> LoginMethod.USERNAME_OTP
        IdentityTab.USERNAME to CredentialTab.PIN -> LoginMethod.USERNAME_PIN
        else -> LoginMethod.USERNAME_PASSWORD
    }

private fun mapGoogleAuthException(exception: Exception): AccountAccessIntent {
    if (exception is ApiException) {
        val message = exception.message.orEmpty()
        AppLog.e(TAG, "mapGoogleAuthException :: ApiException statusCode=${exception.statusCode}", exception)
        if (message.contains("UNREGISTERED_ON_API_CONSOLE", ignoreCase = true) ||
            exception.statusCode == CommonStatusCodes.DEVELOPER_ERROR
        ) {
            return AccountAccessIntent.GoogleAuthError(AuthError.GoogleNotConfigured)
        }
        if (exception.statusCode == CommonStatusCodes.CANCELED) {
            return AccountAccessIntent.GoogleAuthCancelled
        }
    }
    return AccountAccessIntent.GoogleAuthError(AuthError.GoogleSignInFailed)
}

private fun authErrorMessageRes(error: AuthError): Int = when (error) {
    AuthError.MissingRequiredFields -> R.string.auth_error_missing_required
    AuthError.InvalidEmail -> R.string.auth_error_invalid_email
    AuthError.PasswordTooShort -> R.string.auth_error_password_short
    AuthError.PasswordsDoNotMatch -> R.string.auth_error_passwords_mismatch
    AuthError.InvalidPin -> R.string.auth_error_invalid_pin
    AuthError.AccountAlreadyExists -> R.string.auth_error_account_exists
    AuthError.AccountNotFound -> R.string.auth_error_account_not_found
    AuthError.InvalidCredentials -> R.string.auth_error_invalid_credentials
    AuthError.OtpNotAvailableOffline -> R.string.auth_error_otp_offline
    AuthError.PinNotSet -> R.string.auth_error_pin_not_set
    AuthError.GoogleNotConfigured -> R.string.auth_error_google_not_configured
    AuthError.GoogleSignInFailed -> R.string.auth_error_google_failed
    AuthError.FacebookNotConfigured -> R.string.auth_error_facebook_not_configured
    AuthError.FacebookSignInFailed -> R.string.auth_error_facebook_failed
    AuthError.ExternalProviderUnavailable -> R.string.auth_not_configured_message
}

private val FACEBOOK_PERMISSIONS = listOf("email", "public_profile")

private fun isFacebookLoginConfigured(context: Context): Boolean {
    val appId = context.getString(R.string.facebook_app_id).trim()
    val clientToken = context.getString(R.string.facebook_client_token).trim()
    val scheme = context.getString(R.string.fb_login_protocol_scheme).trim()
    return appId.isNotEmpty() &&
        clientToken.isNotEmpty() &&
        scheme.isNotEmpty() &&
        scheme != "fb-unconfigured" &&
        !appId.startsWith("YOUR_", ignoreCase = true) &&
        !clientToken.startsWith("YOUR_", ignoreCase = true) &&
        !scheme.startsWith("fbYOUR_", ignoreCase = true)
}

private tailrec fun Context.findActivityResultRegistryOwner(): ActivityResultRegistryOwner? =
    when (this) {
        is ActivityResultRegistryOwner -> this
        is ContextWrapper -> baseContext.findActivityResultRegistryOwner()
        else -> null
    }

private fun loginFields(method: LoginMethod): List<AuthField> {
    val identityField = when (method) {
        LoginMethod.MOBILE_OTP, LoginMethod.MOBILE_PIN, LoginMethod.MOBILE_PASSWORD ->
            AuthField.MOBILE_NUMBER
        LoginMethod.EMAIL_OTP, LoginMethod.EMAIL_PIN, LoginMethod.EMAIL_PASSWORD ->
            AuthField.EMAIL_ADDRESS
        LoginMethod.USERNAME_OTP, LoginMethod.USERNAME_PIN, LoginMethod.USERNAME_PASSWORD ->
            AuthField.USERNAME
        else -> return emptyList()
    }
    val credentialField = when (method) {
        LoginMethod.MOBILE_OTP, LoginMethod.EMAIL_OTP, LoginMethod.USERNAME_OTP -> AuthField.OTP
        LoginMethod.MOBILE_PIN, LoginMethod.EMAIL_PIN, LoginMethod.USERNAME_PIN -> AuthField.PIN
        else -> AuthField.PASSWORD
    }
    return listOf(identityField, credentialField)
}
