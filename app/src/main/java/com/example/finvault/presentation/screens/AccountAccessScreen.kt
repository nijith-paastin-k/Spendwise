package com.example.finvault.presentation.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.finvault.R
import com.example.finvault.BuildConfig
import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.domain.model.FinVaultDateFormatter
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.CountryDialCode
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.presentation.utils.FinVaultBrandLogo
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
import com.example.finvault.presentation.utils.canUseStrongBiometric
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

enum class AccountAccessMode {
    LOGIN,
    REGISTER
}

enum class PasswordResetMode {
    OTP,
    LINK
}

enum class PasswordResetStep {
    NONE,
    REQUEST,
    VERIFY_OTP,
    LINK_SENT,
    SET_NEW_PASSWORD
}

data class PasswordResetUiState(
    val step: PasswordResetStep = PasswordResetStep.NONE,
    val mode: PasswordResetMode = PasswordResetMode.OTP,
    val channel: PasswordResetChannel = PasswordResetChannel.EMAIL,
    val destination: String = "",
    val otpCode: String = "",
    val resetToken: String? = null,
    val devPreviewCode: String? = null,
    val devResetLink: String? = null,
    val expiresAtMillis: Long = 0L,
    val error: AuthError? = null
)

enum class LoginMethod(@StringRes val labelRes: Int) {
    MOBILE_OTP(R.string.login_mobile_otp),
    MOBILE_PIN(R.string.login_mobile_pin),
    MOBILE_PASSWORD(R.string.login_mobile_password),
    EMAIL_OTP(R.string.login_email_otp),
    EMAIL_PIN(R.string.login_email_pin),
    EMAIL_PASSWORD(R.string.login_email_password),
    USERNAME_OTP(R.string.login_username_otp),
    USERNAME_PIN(R.string.login_username_pin),
    USERNAME_PASSWORD(R.string.login_username_password),
    GOOGLE(R.string.login_google),
    FACEBOOK(R.string.login_facebook),
    X(R.string.login_x),
    MICROSOFT(R.string.login_microsoft),
    GITHUB(R.string.login_github)
}

enum class AuthField(
    @StringRes val labelRes: Int,
    val secret: Boolean = false,
    val multiline: Boolean = false
) {
    FIRST_NAME(R.string.auth_first_name),
    LAST_NAME(R.string.auth_last_name),
    DATE_OF_BIRTH(R.string.auth_date_of_birth),
    GENDER(R.string.auth_gender),
    MOBILE_NUMBER(R.string.auth_mobile_number),
    EMAIL_ADDRESS(R.string.auth_email_address),
    USERNAME(R.string.auth_username),
    OTP(R.string.auth_otp),
    PIN(R.string.auth_pin, secret = true),
    PASSWORD(R.string.auth_password, secret = true),
    CONFIRM_PASSWORD(R.string.auth_confirm_password, secret = true),
    RESIDENTIAL_ADDRESS(R.string.auth_residential_address, multiline = true),
    PERMANENT_ADDRESS(R.string.auth_permanent_address, multiline = true)
}

data class AccountAccessUiState(
    val mode: AccountAccessMode = AccountAccessMode.LOGIN,
    val selectedLoginMethod: LoginMethod? = LoginMethod.EMAIL_PASSWORD,
    val selectedCountry: CountryDialCode = CountryDialCodes.DEFAULT,
    val fields: Map<AuthField, String> = emptyMap(),
    val currentAccount: UserAccount? = null,
    val hasLocalAccount: Boolean = false,
    val isBusy: Boolean = false,
    val error: AuthError? = null,
    @StringRes val statusMessageRes: Int? = null,
    val showNotConfiguredMessage: Boolean = false,
    val showForgotPasswordDialog: Boolean = false,
    val forgotPasswordError: AuthError? = null,
    val showBiometricLoginScreen: Boolean = false,
    val passwordReset: PasswordResetUiState = PasswordResetUiState(),
    val showChangePasswordDialog: Boolean = false,
    val changePasswordError: AuthError? = null
) {
    val fullName: String
        get() = listOfNotNull(
            fields[AuthField.FIRST_NAME]?.trim()?.takeIf(String::isNotEmpty),
            fields[AuthField.LAST_NAME]?.trim()?.takeIf(String::isNotEmpty)
        ).joinToString(" ")
}

sealed interface AccountAccessIntent {
    data class ModeSelected(val mode: AccountAccessMode) : AccountAccessIntent
    data class LoginMethodSelected(val method: LoginMethod) : AccountAccessIntent
    data class CountrySelected(val country: CountryDialCode) : AccountAccessIntent
    data class FieldChanged(val field: AuthField, val value: String) : AccountAccessIntent
    data object SubmitRequested : AccountAccessIntent
    data object OpenBiometricLoginClicked : AccountAccessIntent
    data object CloseBiometricLoginClicked : AccountAccessIntent
    data object BiometricAuthenticated : AccountAccessIntent
    data object ForgotPasswordClicked : AccountAccessIntent
    data object ForgotPasswordDismissed : AccountAccessIntent
    data object PasswordResetBackClicked : AccountAccessIntent
    data object OpenOfflineResetDialogClicked : AccountAccessIntent
    data class PasswordResetModeSelected(val mode: PasswordResetMode) : AccountAccessIntent
    data class PasswordResetChannelSelected(val channel: PasswordResetChannel) : AccountAccessIntent
    data class PasswordResetDestinationChanged(val value: String) : AccountAccessIntent
    data class PasswordResetOtpChanged(val value: String) : AccountAccessIntent
    data object SendPasswordResetOtpRequested : AccountAccessIntent
    data object VerifyPasswordResetOtpRequested : AccountAccessIntent
    data object SendPasswordResetLinkRequested : AccountAccessIntent
    data class PasswordResetLinkOpened(val token: String) : AccountAccessIntent
    data class SaveNewPasswordRequested(
        val newPassword: String,
        val confirmPassword: String
    ) : AccountAccessIntent
    data class ResetPasswordWithPinRequested(
        val identityType: LocalLoginIdentityType,
        val identity: String,
        val pin: String,
        val newPassword: String,
        val confirmPassword: String
    ) : AccountAccessIntent
    data class ResetPasswordWithBiometricRequested(
        val identityType: LocalLoginIdentityType,
        val identity: String,
        val newPassword: String,
        val confirmPassword: String
    ) : AccountAccessIntent
    data object ChangePasswordClicked : AccountAccessIntent
    data object ChangePasswordDismissed : AccountAccessIntent
    data class ChangePasswordRequested(
        val currentPassword: String,
        val newPassword: String,
        val confirmPassword: String
    ) : AccountAccessIntent
    data class GoogleAuthorized(val accessToken: String) : AccountAccessIntent
    data object GoogleAuthCancelled : AccountAccessIntent
    data class GoogleAuthError(val error: AuthError) : AccountAccessIntent
    data class FacebookAuthorized(val accessToken: String) : AccountAccessIntent
    data object FacebookAuthCancelled : AccountAccessIntent
    data class FacebookAuthError(val error: AuthError) : AccountAccessIntent
    data object LogoutRequested : AccountAccessIntent
    data object NoticeDismissed : AccountAccessIntent
}

sealed interface AccountAccessEffect {
    data class ShowDevOtpNotification(val code: String) : AccountAccessEffect
    data class ShowDevResetLinkNotification(val deepLink: String) : AccountAccessEffect
}

private const val TAG = "ACCOUNT ACCESS SCREEN"

private val GOOGLE_IDENTITY_SCOPES = listOf(
    Scope("openid"),
    Scope("email"),
    Scope("profile")
)

internal enum class IdentityTab(val labelRes: Int) {
    EMAIL(R.string.auth_identity_email),
    MOBILE(R.string.auth_identity_mobile),
    USERNAME(R.string.auth_identity_username)
}

internal enum class CredentialTab(val labelRes: Int) {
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
        AppLog.e(TAG, "AccountAccessScreen :: resultCode=${result.resultCode}, hasData=${data != null}")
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
        if (!BuildConfig.GOOGLE_OAUTH_CONFIGURED) {
            onIntent(AccountAccessIntent.GoogleAuthError(AuthError.GoogleNotConfigured))
            return
        }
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
            AppLog.e(TAG, "startFacebookSignIn :: Missing Meta App ID or Client Token in local.properties")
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

    if (signedInAccount == null && state.showBiometricLoginScreen) {
        BiometricLoginScreen(
            isBusy = state.isBusy,
            onBack = { onIntent(AccountAccessIntent.CloseBiometricLoginClicked) },
            onAuthenticated = { onIntent(AccountAccessIntent.BiometricAuthenticated) }
        )
        return
    }

    if (signedInAccount == null && state.passwordReset.step != PasswordResetStep.NONE) {
        PasswordResetFlowScreen(
            state = state,
            onIntent = onIntent
        )
        if (state.showForgotPasswordDialog) {
            ForgotPasswordDialog(
                state = state,
                onCountrySelected = { onIntent(AccountAccessIntent.CountrySelected(it)) },
                onDismiss = { onIntent(AccountAccessIntent.ForgotPasswordDismissed) },
                onSubmitWithPin = { identityType, identity, pin, newPassword, confirmPassword ->
                    onIntent(
                        AccountAccessIntent.ResetPasswordWithPinRequested(
                            identityType = identityType,
                            identity = identity,
                            pin = pin,
                            newPassword = newPassword,
                            confirmPassword = confirmPassword
                        )
                    )
                },
                onSubmitWithBiometric = { identityType, identity, newPassword, confirmPassword ->
                    onIntent(
                        AccountAccessIntent.ResetPasswordWithBiometricRequested(
                            identityType = identityType,
                            identity = identity,
                            newPassword = newPassword,
                            confirmPassword = confirmPassword
                        )
                    )
                }
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(
            start = FinVaultSpacing.screen,
            end = FinVaultSpacing.screen,
            top = FinVaultSpacing.md,
            bottom = FinVaultSpacing.xl
        ),
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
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
                    onChangePassword = { onIntent(AccountAccessIntent.ChangePasswordClicked) },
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
                        onClick = { onIntent(AccountAccessIntent.SubmitRequested) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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

    if (state.showForgotPasswordDialog) {
        ForgotPasswordDialog(
            state = state,
            onCountrySelected = { onIntent(AccountAccessIntent.CountrySelected(it)) },
            onDismiss = { onIntent(AccountAccessIntent.ForgotPasswordDismissed) },
            onSubmitWithPin = { identityType, identity, pin, newPassword, confirmPassword ->
                onIntent(
                    AccountAccessIntent.ResetPasswordWithPinRequested(
                        identityType = identityType,
                        identity = identity,
                        pin = pin,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                )
            },
            onSubmitWithBiometric = { identityType, identity, newPassword, confirmPassword ->
                onIntent(
                    AccountAccessIntent.ResetPasswordWithBiometricRequested(
                        identityType = identityType,
                        identity = identity,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                )
            }
        )
    }

    if (state.showChangePasswordDialog) {
        ChangePasswordDialog(
            isBusy = state.isBusy,
            onDismiss = { onIntent(AccountAccessIntent.ChangePasswordDismissed) },
            onSubmit = { currentPassword, newPassword, confirmPassword ->
                onIntent(
                    AccountAccessIntent.ChangePasswordRequested(
                        currentPassword = currentPassword,
                        newPassword = newPassword,
                        confirmPassword = confirmPassword
                    )
                )
            }
        )
    }
}

@Composable
private fun AuthBrandHeader(mode: AccountAccessMode) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = FinVaultSpacing.sm, bottom = FinVaultSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        FinVaultBrandLogo(
            size = FinVaultDimensions.brandLogo,
            shape = FinVaultShapes.brandLogo
        )
        Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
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
        shape = FinVaultShapes.input,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(FinVaultDimensions.hairline, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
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
                        .height(FinVaultDimensions.segmentedItemHeight)
                        .clip(FinVaultShapes.compact)
                        .clickable { onSelect(mode) },
                    shape = FinVaultShapes.compact,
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
    val context = LocalContext.current
    val activeMethod = state.selectedLoginMethod ?: LoginMethod.EMAIL_PASSWORD
    val [selectedIdentity, selectedCredential] = splitLoginMethod(activeMethod)
    val biometricAvailable = remember(context) { canUseStrongBiometric(context) }
    val showBiometricButton = biometricAvailable && state.hasLocalAccount

    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)) {
                Text(
                    text = stringResource(R.string.auth_login_methods),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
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
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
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

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                loginFields(activeMethod).forEach { field ->
                    AuthInput(field, state, onIntent)
                }
                if (selectedCredential == CredentialTab.PASSWORD) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        TextButton(
                            onClick = { onIntent(AccountAccessIntent.ForgotPasswordClicked) },
                            contentPadding = PaddingValues(
                                horizontal = FinVaultSpacing.xs,
                                vertical = FinVaultSpacing.xxs
                            ),
                            modifier = Modifier.align(Alignment.CenterEnd)
                        ) {
                            Text(
                                text = stringResource(R.string.auth_forgot_password),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                if (selectedCredential == CredentialTab.OTP) {
                    Text(
                        text = stringResource(R.string.auth_data_not_saved),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)) {
                PrimaryAuthButton(
                    text = stringResource(
                        if (state.isBusy) R.string.auth_working
                        else R.string.auth_login
                    ),
                    isBusy = state.isBusy,
                    onClick = { onIntent(AccountAccessIntent.SubmitRequested) },
                    modifier = Modifier.fillMaxWidth()
                )
                if (showBiometricButton) {
                    OutlinedButton(
                        onClick = { onIntent(AccountAccessIntent.OpenBiometricLoginClicked) },
                        enabled = !state.isBusy,
                        shape = FinVaultShapes.input,
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(FinVaultDimensions.authSecondaryButtonHeight)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fingerprint),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FinVaultDimensions.iconMd)
                        )
                        Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                        Text(
                            text = stringResource(R.string.auth_sign_in_with_biometrics),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegistrationPersonalCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            CardSectionHeader(
                icon = Icons.Filled.Person,
                title = stringResource(R.string.auth_personal_details)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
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
                    modifier = Modifier.padding(horizontal = FinVaultSpacing.xxs)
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
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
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
    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            space = FinVaultSpacing.sm,
            alignment = Alignment.CenterHorizontally
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SocialProviderIconButton(
            iconRes = R.drawable.ic_social_google,
            contentDescription = stringResource(R.string.login_google),
            tint = Color.Unspecified,
            enabled = enabled,
            onClick = onGoogleClick
        )
        SocialProviderIconButton(
            iconRes = R.drawable.ic_social_facebook,
            contentDescription = stringResource(R.string.login_facebook),
            tint = Color.Unspecified,
            enabled = enabled,
            onClick = { onOtherClick(LoginMethod.FACEBOOK) }
        )
        SocialProviderIconButton(
            iconRes = R.drawable.ic_social_x,
            contentDescription = stringResource(R.string.login_x),
            tint = MaterialTheme.colorScheme.onSurface,
            enabled = enabled,
            onClick = { onOtherClick(LoginMethod.X) }
        )
        SocialProviderIconButton(
            iconRes = R.drawable.ic_social_microsoft,
            contentDescription = stringResource(R.string.login_microsoft),
            tint = Color.Unspecified,
            enabled = enabled,
            onClick = { onOtherClick(LoginMethod.MICROSOFT) }
        )
        SocialProviderIconButton(
            iconRes = R.drawable.ic_social_github,
            contentDescription = stringResource(R.string.login_github),
            tint = MaterialTheme.colorScheme.onSurface,
            enabled = enabled,
            onClick = { onOtherClick(LoginMethod.GITHUB) }
        )
    }
}

@Composable
private fun SocialProviderIconButton(
    iconRes: Int,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(54.dp),
        shape = FinVaultShapes.card,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
        ),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(FinVaultDimensions.icon)
            )
        }
    }
}

@Composable
private fun SignedInAccountSection(
    account: UserAccount,
    isBusy: Boolean,
    statusMessageRes: Int?,
    onChangePassword: () -> Unit,
    onLogout: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        statusMessageRes?.let { statusRes ->
            StatusCallout(
                message = stringResource(statusRes),
                isError = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(FinVaultShapes.hero)
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                        )
                    )
                )
                .padding(FinVaultSpacing.lg)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.avatarLg)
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
                Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)) {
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
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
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
                    FinVaultDateFormatter.formatDob(account.dateOfBirth)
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
        if (account.provider == AuthProvider.LOCAL && account.hasPassword) {
            OutlinedButton(
                onClick = onChangePassword,
                enabled = !isBusy,
                shape = FinVaultShapes.input,
                border = BorderStroke(
                    FinVaultDimensions.hairline,
                    MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(FinVaultDimensions.authSecondaryButtonHeight)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(FinVaultDimensions.iconMd),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                Text(
                    text = stringResource(R.string.auth_change_password),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        OutlinedButton(
            onClick = onLogout,
            enabled = !isBusy,
            shape = FinVaultShapes.input,
            border = BorderStroke(
                FinVaultDimensions.hairline,
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.authSecondaryButtonHeight)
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

internal fun splitLoginMethod(method: LoginMethod): Pair<IdentityTab, CredentialTab> = when (method) {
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

internal fun loginFields(method: LoginMethod): List<AuthField> {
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
