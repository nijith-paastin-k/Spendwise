package com.example.finvault.presentation.screens

import android.content.Context
import android.content.ContextWrapper
import com.example.finvault.presentation.utils.AppLog
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.finvault.R
import com.example.finvault.presentation.utils.FinVaultDateFormatter
import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.presentation.utils.CountryDialCode
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.UserAccount
import com.example.finvault.presentation.utils.FinVaultBrandLogo
import com.example.finvault.presentation.utils.FinVaultCard
import com.example.finvault.presentation.utils.canUseStrongBiometric
import com.example.finvault.presentation.utils.FinVaultDimensions
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.presentation.utils.FinVaultShapes
import com.example.finvault.presentation.utils.FinVaultSpacing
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
import android.content.Intent
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.example.finvault.BuildConfig
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import java.util.TimeZone
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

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
    FINGERPRINT(R.string.login_fingerprint),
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
internal fun CompactOptionPill(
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
            .height(FinVaultDimensions.chipHeight)
            .clip(FinVaultShapes.compact)
            .clickable(onClick = onClick),
        shape = FinVaultShapes.compact,
        color = bgColor,
        border = BorderStroke(FinVaultDimensions.hairline, borderColor)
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
internal fun PrimaryAuthButton(
    text: String,
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        shape = FinVaultShapes.input,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier.height(FinVaultDimensions.authPrimaryButtonHeight)
    ) {
        if (isBusy) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = FinVaultSpacing.xs)
                    .size(FinVaultDimensions.iconMd),
                strokeWidth = FinVaultDimensions.strokeWidth,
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
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Box(
            modifier = Modifier
                .size(FinVaultDimensions.sectionIconBadge)
                .clip(FinVaultShapes.badge)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconSm),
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
            .padding(vertical = FinVaultSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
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
internal fun StatusCallout(
    message: String,
    isError: Boolean
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = FinVaultShapes.compact,
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(FinVaultDimensions.hairline, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = accent,
            modifier = Modifier.padding(
                horizontal = FinVaultSpacing.md,
                vertical = FinVaultSpacing.sm
            )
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
        value = FinVaultDateFormatter.formatDob(value),
        onValueChange = {},
        readOnly = true,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dob-picker-field"),
        shape = FinVaultShapes.input,
        label = { Text(stringResource(R.string.auth_date_of_birth)) },
        placeholder = { Text(stringResource(R.string.auth_select_dob_hint)) },
        singleLine = true,
        colors = authTextFieldColors(),
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.DateRange,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconMd),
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
                            start = FinVaultSpacing.lg,
                            top = FinVaultSpacing.md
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
        verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
    ) {
        Text(
            text = stringResource(R.string.auth_gender),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        GENDER_OPTIONS.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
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
                            .defaultMinSize(minHeight = FinVaultDimensions.radioCardMinHeight)
                            .clip(FinVaultShapes.input)
                            .selectable(
                                selected = isSelected,
                                onClick = { onGenderSelected(optionLabel) },
                                role = Role.RadioButton
                            ),
                        shape = FinVaultShapes.input,
                        color = bgColor,
                        border = BorderStroke(FinVaultDimensions.hairline, borderColor)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = FinVaultSpacing.sm,
                                vertical = FinVaultSpacing.xs
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(FinVaultDimensions.iconMd)
                                    .clip(CircleShape)
                                    .border(
                                        width = FinVaultDimensions.strokeWidth,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.secondary,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(FinVaultDimensions.radioDot)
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

    if (field == AuthField.MOBILE_NUMBER) {
        var showCountryPicker by remember { mutableStateOf(false) }
        val selectedCountry = state.selectedCountry
        OutlinedTextField(
            value = value,
            onValueChange = { onIntent(AccountAccessIntent.FieldChanged(field, it)) },
            modifier = Modifier.fillMaxWidth(),
            shape = FinVaultShapes.input,
            label = { Text(stringResource(labelRes)) },
            leadingIcon = {
                CountryDialCodeTrigger(
                    country = selectedCountry,
                    onClick = { showCountryPicker = true }
                )
            },
            supportingText = {
                MobileDigitCounterText(
                    country = selectedCountry,
                    currentLength = value.length
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = authTextFieldColors()
        )
        if (showCountryPicker) {
            CountryDialCodePickerSheet(
                selectedCountry = selectedCountry,
                onSelect = { country ->
                    onIntent(AccountAccessIntent.CountrySelected(country))
                    showCountryPicker = false
                },
                onDismiss = { showCountryPicker = false }
            )
        }
        return
    }

    val leadingIconVector = if (showLeadingIcon) fieldIcon(field) else null
    val leadingIconContent: (@Composable () -> Unit)? = leadingIconVector?.let { icon ->
        {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(FinVaultDimensions.iconMd),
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
            shape = FinVaultShapes.input,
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
            shape = FinVaultShapes.input,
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
internal fun CountryDialCodeTrigger(
    country: CountryDialCode,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(FinVaultShapes.compact)
            .clickable(onClick = onClick)
            .padding(start = FinVaultSpacing.sm, end = FinVaultSpacing.xs, top = FinVaultSpacing.xs, bottom = FinVaultSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
    ) {
        Text(
            text = country.flagEmoji,
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = country.dialCode,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Icon(
            imageVector = Icons.Filled.ArrowDropDown,
            contentDescription = stringResource(R.string.auth_country_selector_cd),
            modifier = Modifier.size(FinVaultDimensions.iconSm),
            tint = MaterialTheme.colorScheme.secondary
        )
        Spacer(
            modifier = Modifier
                .width(FinVaultDimensions.strokeWidth)
                .height(FinVaultDimensions.iconMd)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CountryDialCodePickerSheet(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val trimmed = query.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            CountryDialCodes.ALL
        } else {
            CountryDialCodes.ALL.filter { country ->
                country.name.lowercase(Locale.ROOT).contains(trimmed) ||
                    country.isoCode.lowercase(Locale.ROOT).contains(trimmed) ||
                    country.dialCode.contains(trimmed)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinVaultSpacing.md)
                .padding(bottom = FinVaultSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
        ) {
            Text(
                text = stringResource(R.string.auth_country_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.auth_country_picker_search)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.entries_clear_short),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                colors = authTextFieldColors()
            )
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = FinVaultSpacing.lg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.auth_country_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinVaultDimensions.iconLg * 10)
                ) {
                    items(
                        items = filtered,
                        key = { "${it.isoCode}_${it.dialCode}" }
                    ) { country ->
                        val isSelected = country.isoCode == selectedCountry.isoCode &&
                            country.dialCode == selectedCountry.dialCode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(FinVaultShapes.input)
                                .background(
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSelect(country) }
                                .padding(
                                    horizontal = FinVaultSpacing.sm,
                                    vertical = FinVaultSpacing.sm
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
                        ) {
                            Text(
                                text = country.flagEmoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = country.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = country.dialCode,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(FinVaultDimensions.iconSm),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun authTextFieldColors() = OutlinedTextFieldDefaults.colors(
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

internal fun authErrorMessageRes(error: AuthError): Int = when (error) {
    AuthError.MissingRequiredFields -> R.string.auth_error_missing_required
    AuthError.InvalidEmail -> R.string.auth_error_invalid_email
    AuthError.PasswordTooShort -> R.string.auth_error_password_short
    AuthError.PasswordsDoNotMatch -> R.string.auth_error_passwords_mismatch
    AuthError.InvalidPin -> R.string.auth_error_invalid_pin
    AuthError.AccountAlreadyExists -> R.string.auth_error_account_exists
    AuthError.AccountNotFound -> R.string.auth_error_account_not_found
    AuthError.InvalidCredentials -> R.string.auth_error_invalid_credentials
    AuthError.CurrentPasswordIncorrect -> R.string.auth_error_current_password_incorrect
    AuthError.OtpNotAvailableOffline -> R.string.auth_error_otp_offline
    AuthError.PinNotSet -> R.string.auth_error_pin_not_set
    AuthError.GoogleNotConfigured -> R.string.auth_error_google_not_configured
    AuthError.GoogleSignInFailed -> R.string.auth_error_google_failed
    AuthError.FacebookNotConfigured -> R.string.auth_error_facebook_not_configured
    AuthError.FacebookSignInFailed -> R.string.auth_error_facebook_failed
    AuthError.ExternalProviderUnavailable -> R.string.auth_not_configured_message
    AuthError.InvalidOtp -> R.string.auth_error_invalid_otp
    AuthError.OtpExpired -> R.string.auth_error_otp_expired
    AuthError.OtpTooManyAttempts -> R.string.auth_error_otp_too_many_attempts
    AuthError.InvalidResetLink -> R.string.auth_error_invalid_reset_link
    AuthError.InvalidMobileNumber -> R.string.auth_error_invalid_mobile
}

@Composable
internal fun MobileDigitCounterText(
    country: CountryDialCode,
    currentLength: Int
) {
    val text = if (country.minDigits == country.maxDigits) {
        stringResource(R.string.auth_mobile_digits_exact, currentLength, country.maxDigits)
    } else {
        stringResource(
            R.string.auth_mobile_digits_range,
            currentLength,
            country.minDigits,
            country.maxDigits
        )
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary
    )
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

private tailrec fun Context.findFragmentActivity(): FragmentActivity? =
    when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }

@Composable
private fun BiometricLoginScreen(
    isBusy: Boolean,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current

    BackHandler(onBack = onBack)

    val triggerPrompt: () -> Unit = {
        if (!isBusy) {
            context.findFragmentActivity()?.let { activity ->
                showBiometricPrompt(
                    activity = activity,
                    title = activity.getString(R.string.auth_biometric_prompt_title),
                    subtitle = activity.getString(R.string.auth_biometric_prompt_subtitle),
                    negativeText = activity.getString(R.string.cancel_action),
                    onSuccess = onAuthenticated,
                    onError = { message ->
                        AppToast.showError(
                            message = message ?: activity.getString(R.string.auth_biometric_failed)
                        )
                    }
                )
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "biometric-pulse")
    val outerScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "biometric-outer-scale"
    )
    val outerAlpha by pulseTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "biometric-outer-alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FinVaultSpacing.screen, vertical = FinVaultSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    FinVaultDimensions.hairline,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                ),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.auth_biometric_back_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(FinVaultDimensions.iconMd)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.auth_biometric_screen_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.auth_biometric_screen_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = FinVaultSpacing.lg)
            )
        }

        Spacer(modifier = Modifier.height(FinVaultSpacing.xl))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(176.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(168.dp)
                    .graphicsLayer {
                        scaleX = outerScale
                        scaleY = outerScale
                        alpha = outerAlpha
                    }
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Surface(
                onClick = triggerPrompt,
                enabled = !isBusy,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                border = BorderStroke(
                    FinVaultDimensions.hairline,
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                ),
                modifier = Modifier.size(128.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fingerprint),
                        contentDescription = stringResource(R.string.auth_biometric_login_cd),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1.2f))

        Button(
            onClick = triggerPrompt,
            enabled = !isBusy,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(FinVaultDimensions.authPrimaryButtonHeight)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = FinVaultSpacing.xs)
                        .size(FinVaultDimensions.iconMd),
                    strokeWidth = FinVaultDimensions.strokeWidth,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
            Text(
                text = stringResource(
                    if (isBusy) R.string.auth_working
                    else R.string.auth_scan_fingerprint
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(FinVaultSpacing.md))
    }
}

private fun showBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    negativeText: String,
    onSuccess: () -> Unit,
    onError: (String?) -> Unit = {}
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

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onError(errString.toString().takeIf { it.isNotBlank() })
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError(null)
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        .setNegativeButtonText(negativeText)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info)
}

@Composable
private fun ForgotPasswordDialog(
    state: AccountAccessUiState,
    onCountrySelected: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit,
    onSubmitWithPin: (
        identityType: LocalLoginIdentityType,
        identity: String,
        pin: String,
        newPassword: String,
        confirmPassword: String
    ) -> Unit,
    onSubmitWithBiometric: (
        identityType: LocalLoginIdentityType,
        identity: String,
        newPassword: String,
        confirmPassword: String
    ) -> Unit
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { canUseStrongBiometric(context) }
    val initialTab = remember {
        splitLoginMethod(state.selectedLoginMethod ?: LoginMethod.EMAIL_PASSWORD).first
    }
    var selectedTab by remember { mutableStateOf(initialTab) }
    var identity by remember {
        mutableStateOf(
            when (initialTab) {
                IdentityTab.EMAIL -> state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                IdentityTab.MOBILE -> state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                IdentityTab.USERNAME -> state.fields[AuthField.USERNAME].orEmpty()
            }
        )
    }
    var showCountryPicker by remember { mutableStateOf(false) }
    val pinState = rememberTextFieldState()
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    val identityType = when (selectedTab) {
        IdentityTab.EMAIL -> LocalLoginIdentityType.EMAIL
        IdentityTab.MOBILE -> LocalLoginIdentityType.MOBILE
        IdentityTab.USERNAME -> LocalLoginIdentityType.USERNAME
    }

    AlertDialog(
        onDismissRequest = { if (!state.isBusy) onDismiss() },
        title = { Text(stringResource(R.string.auth_forgot_password_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                Text(
                    text = stringResource(R.string.auth_forgot_password_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    IdentityTab.entries.forEach { tab ->
                        CompactOptionPill(
                            text = stringResource(tab.labelRes),
                            selected = tab == selectedTab,
                            onClick = {
                                if (selectedTab != tab) {
                                    selectedTab = tab
                                    identity = when (tab) {
                                        IdentityTab.EMAIL -> state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                                        IdentityTab.MOBILE -> state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                                        IdentityTab.USERNAME -> state.fields[AuthField.USERNAME].orEmpty()
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (selectedTab == IdentityTab.MOBILE) {
                    LaunchedEffect(state.selectedCountry, selectedTab) {
                        val sanitized = CountryDialCodes.sanitizeLocalDigits(
                            state.selectedCountry,
                            identity
                        )
                        if (sanitized != identity) {
                            identity = sanitized
                        }
                    }
                    OutlinedTextField(
                        value = identity,
                        onValueChange = { raw ->
                            if (raw.trim().startsWith("+")) {
                                val [country, local] = CountryDialCodes.splitStoredNumber(raw)
                                onCountrySelected(country)
                                identity = CountryDialCodes.sanitizeLocalDigits(country, local)
                            } else {
                                identity = CountryDialCodes.sanitizeLocalDigits(
                                    state.selectedCountry,
                                    raw
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_mobile_number)) },
                        leadingIcon = {
                            CountryDialCodeTrigger(
                                country = state.selectedCountry,
                                onClick = { showCountryPicker = true }
                            )
                        },
                        supportingText = {
                            MobileDigitCounterText(
                                country = state.selectedCountry,
                                currentLength = identity.length
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = authTextFieldColors()
                    )
                } else {
                    OutlinedTextField(
                        value = identity,
                        onValueChange = { identity = it },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = {
                            Text(
                                stringResource(
                                    if (selectedTab == IdentityTab.EMAIL) R.string.auth_email_address
                                    else R.string.auth_username
                                )
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (selectedTab == IdentityTab.EMAIL) {
                                KeyboardType.Email
                            } else {
                                KeyboardType.Text
                            }
                        ),
                        colors = authTextFieldColors()
                    )
                }
                OutlinedSecureTextField(
                    state = pinState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_pin)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = newPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = confirmPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                if (biometricAvailable) {
                    OutlinedButton(
                        onClick = {
                            context.findFragmentActivity()?.let { activity ->
                                showBiometricPrompt(
                                    activity = activity,
                                    title = activity.getString(R.string.auth_forgot_password_title),
                                    subtitle = activity.getString(R.string.auth_forgot_password_biometric_prompt),
                                    negativeText = activity.getString(R.string.cancel_action),
                                    onSuccess = {
                                        onSubmitWithBiometric(
                                            identityType,
                                            identity,
                                            newPasswordState.text.toString(),
                                            confirmPasswordState.text.toString()
                                        )
                                    }
                                )
                            }
                        },
                        enabled = !state.isBusy,
                        shape = FinVaultShapes.input,
                        border = BorderStroke(
                            FinVaultDimensions.hairline,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_fingerprint),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(FinVaultDimensions.iconMd)
                        )
                        Spacer(modifier = Modifier.width(FinVaultSpacing.xs))
                        Text(stringResource(R.string.auth_forgot_password_verify_biometric))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSubmitWithPin(
                        identityType,
                        identity,
                        pinState.text.toString(),
                        newPasswordState.text.toString(),
                        confirmPasswordState.text.toString()
                    )
                },
                enabled = !state.isBusy
            ) {
                Text(stringResource(R.string.auth_forgot_password_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isBusy) {
                Text(stringResource(R.string.cancel_action))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )

    if (showCountryPicker) {
        CountryDialCodePickerSheet(
            selectedCountry = state.selectedCountry,
            onSelect = { country ->
                onCountrySelected(country)
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun ChangePasswordDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit
) {
    val currentPasswordState = rememberTextFieldState()
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text(stringResource(R.string.auth_change_password_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.sm)
            ) {
                OutlinedSecureTextField(
                    state = currentPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_current_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = newPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
                OutlinedSecureTextField(
                    state = confirmPasswordState,
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = authTextFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSubmit(
                        currentPasswordState.text.toString(),
                        newPasswordState.text.toString(),
                        confirmPasswordState.text.toString()
                    )
                },
                enabled = !isBusy
            ) {
                Text(stringResource(R.string.auth_change_password_submit))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text(stringResource(R.string.cancel_action))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface
    )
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

@Composable
internal fun PasswordResetFlowScreen(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    BackHandler {
        onIntent(AccountAccessIntent.PasswordResetBackClicked)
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onIntent(AccountAccessIntent.PasswordResetBackClicked) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.auth_reset_back)
                    )
                }
                Text(
                    text = stringResource(
                        when (reset.step) {
                            PasswordResetStep.VERIFY_OTP -> R.string.auth_verify_otp_title
                            PasswordResetStep.LINK_SENT -> R.string.auth_link_sent_title
                            PasswordResetStep.SET_NEW_PASSWORD -> R.string.auth_set_new_password_title
                            else -> R.string.auth_forgot_password_title
                        }
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        when (reset.step) {
            PasswordResetStep.REQUEST -> item {
                RequestResetCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.VERIFY_OTP -> item {
                VerifyOtpCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.LINK_SENT -> item {
                LinkSentCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.SET_NEW_PASSWORD -> item {
                SetNewPasswordCard(state = state, onIntent = onIntent)
            }
            PasswordResetStep.NONE -> Unit
        }
    }
}

@Composable
private fun RequestResetCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    var showCountryPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Text(
                    text = stringResource(R.string.auth_reset_request_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                ) {
                    CompactOptionPill(
                        text = stringResource(R.string.auth_reset_method_otp),
                        selected = reset.mode == PasswordResetMode.OTP,
                        onClick = { onIntent(AccountAccessIntent.PasswordResetModeSelected(PasswordResetMode.OTP)) },
                        modifier = Modifier.weight(1f)
                    )
                    CompactOptionPill(
                        text = stringResource(R.string.auth_reset_method_link),
                        selected = reset.mode == PasswordResetMode.LINK,
                        onClick = { onIntent(AccountAccessIntent.PasswordResetModeSelected(PasswordResetMode.LINK)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (reset.mode == PasswordResetMode.OTP) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
                    ) {
                        CompactOptionPill(
                            text = stringResource(R.string.auth_reset_channel_email),
                            selected = reset.channel == PasswordResetChannel.EMAIL,
                            onClick = {
                                onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.EMAIL))
                            },
                            modifier = Modifier.weight(1f)
                        )
                        CompactOptionPill(
                            text = stringResource(R.string.auth_reset_channel_sms),
                            selected = reset.channel == PasswordResetChannel.SMS,
                            onClick = {
                                onIntent(AccountAccessIntent.PasswordResetChannelSelected(PasswordResetChannel.SMS))
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                if (reset.mode == PasswordResetMode.OTP && reset.channel == PasswordResetChannel.SMS) {
                    OutlinedTextField(
                        value = reset.destination,
                        onValueChange = { onIntent(AccountAccessIntent.PasswordResetDestinationChanged(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_mobile_number)) },
                        leadingIcon = {
                            CountryDialCodeTrigger(
                                country = state.selectedCountry,
                                onClick = { showCountryPicker = true }
                            )
                        },
                        supportingText = {
                            MobileDigitCounterText(
                                country = state.selectedCountry,
                                currentLength = reset.destination.length
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = authTextFieldColors()
                    )
                } else {
                    OutlinedTextField(
                        value = reset.destination,
                        onValueChange = { onIntent(AccountAccessIntent.PasswordResetDestinationChanged(it)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = FinVaultShapes.input,
                        label = { Text(stringResource(R.string.auth_email_address)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Email,
                                contentDescription = null,
                                modifier = Modifier.size(FinVaultDimensions.iconMd),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = authTextFieldColors()
                    )
                }

                PrimaryAuthButton(
                    text = stringResource(
                        when {
                            state.isBusy -> R.string.auth_working
                            reset.mode == PasswordResetMode.LINK -> R.string.auth_reset_send_link
                            else -> R.string.auth_reset_send_otp
                        }
                    ),
                    isBusy = state.isBusy,
                    onClick = {
                        if (reset.mode == PasswordResetMode.LINK) {
                            onIntent(AccountAccessIntent.SendPasswordResetLinkRequested)
                        } else {
                            onIntent(AccountAccessIntent.SendPasswordResetOtpRequested)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xxs)
        ) {
            Text(
                text = stringResource(R.string.auth_reset_offline_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            TextButton(onClick = { onIntent(AccountAccessIntent.OpenOfflineResetDialogClicked) }) {
                Text(
                    text = stringResource(R.string.auth_reset_use_pin_biometric),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }

    if (showCountryPicker) {
        CountryDialCodePickerSheet(
            selectedCountry = state.selectedCountry,
            onSelect = { country ->
                onIntent(AccountAccessIntent.CountrySelected(country))
                showCountryPicker = false
            },
            onDismiss = { showCountryPicker = false }
        )
    }
}

@Composable
private fun VerifyOtpCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val reset = state.passwordReset
    var cooldownSeconds by remember(reset.expiresAtMillis) { mutableIntStateOf(RESEND_COOLDOWN_SECONDS) }

    LaunchedEffect(reset.expiresAtMillis) {
        while (cooldownSeconds > 0) {
            delay(1.seconds)
            cooldownSeconds--
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        if (BuildConfig.DEBUG && !reset.devPreviewCode.isNullOrBlank()) {
            DevPreviewBanner(
                text = stringResource(R.string.auth_dev_otp_preview, reset.devPreviewCode),
                actionLabel = stringResource(R.string.auth_dev_otp_autofill),
                onAction = {
                    onIntent(AccountAccessIntent.PasswordResetOtpChanged(reset.devPreviewCode))
                }
            )
        }

        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Text(
                    text = stringResource(
                        R.string.auth_verify_otp_subtitle,
                        maskDestination(reset.channel, reset.destination)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                OutlinedTextField(
                    value = reset.otpCode,
                    onValueChange = { onIntent(AccountAccessIntent.PasswordResetOtpChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = FinVaultShapes.input,
                    label = { Text(stringResource(R.string.auth_verify_otp_label)) },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center,
                        letterSpacing = FinVaultSpacing.xs.value.sp
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = authTextFieldColors()
                )

                PrimaryAuthButton(
                    text = stringResource(
                        if (state.isBusy) R.string.auth_working
                        else R.string.auth_verify_otp_submit
                    ),
                    isBusy = state.isBusy,
                    onClick = { onIntent(AccountAccessIntent.VerifyPasswordResetOtpRequested) },
                    modifier = Modifier.fillMaxWidth()
                )

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (cooldownSeconds > 0) {
                        Text(
                            text = stringResource(R.string.auth_verify_otp_resend_countdown, cooldownSeconds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else {
                        TextButton(
                            onClick = { onIntent(AccountAccessIntent.SendPasswordResetOtpRequested) },
                            enabled = !state.isBusy
                        ) {
                            Text(stringResource(R.string.auth_verify_otp_resend))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkSentCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val context = LocalContext.current
    val reset = state.passwordReset

    Column(verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)) {
        FinVaultCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinVaultSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(FinVaultDimensions.avatarLg)
                        .clip(FinVaultShapes.card)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(FinVaultDimensions.icon)
                    )
                }
                Text(
                    text = stringResource(R.string.auth_link_sent_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.auth_link_sent_subtitle, reset.destination),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )

                if (BuildConfig.DEBUG && !reset.devResetLink.isNullOrBlank()) {
                    DevPreviewBanner(
                        text = stringResource(R.string.auth_dev_link_preview, reset.devResetLink),
                        actionLabel = stringResource(R.string.auth_link_sent_open_dev),
                        onAction = {
                            val deepLinkIntent = Intent(Intent.ACTION_VIEW, reset.devResetLink.toUri()).apply {
                                setPackage(context.packageName)
                            }
                            runCatching {
                                context.startActivity(deepLinkIntent)
                            }.onFailure {
                                val token = reset.devResetLink.toUri().getQueryParameter("token").orEmpty()
                                onIntent(AccountAccessIntent.PasswordResetLinkOpened(token))
                            }
                        }
                    )
                }

                OutlinedButton(
                    onClick = { onIntent(AccountAccessIntent.SendPasswordResetLinkRequested) },
                    enabled = !state.isBusy,
                    shape = FinVaultShapes.input,
                    border = BorderStroke(FinVaultDimensions.hairline, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FinVaultDimensions.authSecondaryButtonHeight)
                ) {
                    Text(stringResource(R.string.auth_link_sent_resend))
                }

                TextButton(onClick = { onIntent(AccountAccessIntent.PasswordResetBackClicked) }) {
                    Text(stringResource(R.string.auth_link_sent_back_login))
                }
            }
        }
    }
}

@Composable
private fun SetNewPasswordCard(
    state: AccountAccessUiState,
    onIntent: (AccountAccessIntent) -> Unit
) {
    val newPasswordState = rememberTextFieldState()
    val confirmPasswordState = rememberTextFieldState()

    FinVaultCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.md)
        ) {
            Text(
                text = stringResource(R.string.auth_set_new_password_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            OutlinedSecureTextField(
                state = newPasswordState,
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                label = { Text(stringResource(R.string.auth_new_password)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = authTextFieldColors()
            )

            OutlinedSecureTextField(
                state = confirmPasswordState,
                modifier = Modifier.fillMaxWidth(),
                shape = FinVaultShapes.input,
                label = { Text(stringResource(R.string.auth_confirm_new_password)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(FinVaultDimensions.iconMd),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = authTextFieldColors()
            )

            PrimaryAuthButton(
                text = stringResource(
                    if (state.isBusy) R.string.auth_working
                    else R.string.auth_set_new_password_submit
                ),
                isBusy = state.isBusy,
                onClick = {
                    onIntent(
                        AccountAccessIntent.SaveNewPasswordRequested(
                            newPassword = newPasswordState.text.toString(),
                            confirmPassword = confirmPasswordState.text.toString()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DevPreviewBanner(
    text: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        shape = FinVaultShapes.input,
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
        border = BorderStroke(
            FinVaultDimensions.hairline,
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinVaultSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FinVaultSpacing.xs)
        ) {
            Text(
                text = stringResource(R.string.auth_dev_preview_badge),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(FinVaultSpacing.xxs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(
                        horizontal = FinVaultSpacing.sm,
                        vertical = FinVaultSpacing.xxs
                    )
                ) {
                    Text(
                        text = actionLabel,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(FinVaultSpacing.xxs))
                }
            }
        }
    }
}

private fun maskDestination(channel: PasswordResetChannel, destination: String): String {
    val trimmed = destination.trim()
    return when (channel) {
        PasswordResetChannel.EMAIL -> {
            val local = trimmed.substringBefore("@")
            val domain = trimmed.substringAfter("@", missingDelimiterValue = "")
            if (domain.isEmpty() || local.length <= 2) trimmed
            else "${local.take(2)}***@$domain"
        }
        PasswordResetChannel.SMS -> {
            val digits = trimmed.filter(Char::isDigit)
            if (digits.length <= 4) trimmed
            else "${trimmed.takeWhile { !it.isDigit() }}••••••${digits.takeLast(4)}"
        }
    }
}

private const val RESEND_COOLDOWN_SECONDS = 30
