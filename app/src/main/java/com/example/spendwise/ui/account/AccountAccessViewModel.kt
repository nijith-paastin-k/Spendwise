package com.example.spendwise.ui.account

import androidx.lifecycle.viewModelScope
import com.example.spendwise.R
import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.core.mvi.MviViewModel
import com.example.spendwise.ui.theme.AppToast
import com.example.spendwise.data.auth.FacebookUserInfoClient
import com.example.spendwise.data.auth.GoogleUserInfoClient
import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.AuthException
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.auth.LocalLoginCredentialType
import com.example.spendwise.domain.auth.LocalLoginIdentityType
import com.example.spendwise.domain.auth.RegistrationRequest
import com.example.spendwise.domain.notifications.NotificationMessage
import com.example.spendwise.domain.notifications.NotificationMessageRepository
import com.example.spendwise.domain.preferences.NotificationCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class AccountAccessViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleUserInfoClient: GoogleUserInfoClient,
    private val facebookUserInfoClient: FacebookUserInfoClient,
    private val notificationMessageRepository: NotificationMessageRepository
) :
    MviViewModel<AccountAccessIntent, AccountAccessUiState, AccountAccessEffect>(AccountAccessUiState()) {

    private var isObservingSession = false

    fun observeSession() {
        if (isObservingSession) return
        isObservingSession = true
        viewModelScope.launch {
            authRepository.currentAccount.collect { account ->
                updateState { state ->
                    val signedOutFromActive = account == null && state.currentAccount != null
                    if (signedOutFromActive) {
                        state.copy(
                            currentAccount = null,
                            mode = AccountAccessMode.LOGIN,
                            selectedLoginMethod = LoginMethod.EMAIL_PASSWORD,
                            fields = emptyMap(),
                            error = null,
                            statusMessageRes = R.string.auth_status_logged_out
                        )
                    } else {
                        state.copy(currentAccount = account)
                    }
                }
            }
        }
    }

    override fun onIntent(intent: AccountAccessIntent) {
        when (intent) {
            is AccountAccessIntent.ModeSelected -> updateState {
                it.copy(
                    mode = intent.mode,
                    selectedLoginMethod = if (intent.mode == AccountAccessMode.LOGIN) {
                        LoginMethod.EMAIL_PASSWORD
                    } else {
                        null
                    },
                    fields = emptyMap(),
                    error = null,
                    statusMessageRes = null,
                    showNotConfiguredMessage = false
                )
            }

            is AccountAccessIntent.LoginMethodSelected -> updateState {
                val isUnavailableExternal = intent.method in UNAVAILABLE_EXTERNAL_METHODS
                val isExternalOAuth = intent.method == LoginMethod.GOOGLE ||
                    intent.method == LoginMethod.FACEBOOK
                it.copy(
                    selectedLoginMethod = when {
                        isUnavailableExternal || isExternalOAuth -> it.selectedLoginMethod
                        else -> intent.method
                    },
                    error = null,
                    statusMessageRes = null,
                    showNotConfiguredMessage = isUnavailableExternal
                )
            }

            is AccountAccessIntent.FieldChanged -> updateState {
                it.copy(
                    fields = it.fields + (intent.field to intent.value),
                    error = null
                )
            }

            AccountAccessIntent.SubmitRequested -> {
                if (uiState.value.mode == AccountAccessMode.REGISTER) {
                    registerLocal()
                } else {
                    loginLocal()
                }
            }

            is AccountAccessIntent.GoogleAuthorized -> completeGoogleSignIn(intent.accessToken)

            AccountAccessIntent.GoogleAuthCancelled -> updateState {
                it.copy(isBusy = false)
            }

            is AccountAccessIntent.GoogleAuthError -> {
                AppToast.showError(
                    message = intent.error.defaultMessage,
                    messageRes = authErrorFallbackRes(intent.error)
                )
                updateState {
                    it.copy(
                        isBusy = false,
                        error = intent.error,
                        statusMessageRes = null
                    )
                }
            }

            is AccountAccessIntent.FacebookAuthorized -> completeFacebookSignIn(intent.accessToken)

            AccountAccessIntent.FacebookAuthCancelled -> updateState {
                it.copy(isBusy = false)
            }

            is AccountAccessIntent.FacebookAuthError -> {
                AppToast.showError(
                    message = intent.error.defaultMessage,
                    messageRes = authErrorFallbackRes(intent.error)
                )
                updateState {
                    it.copy(
                        isBusy = false,
                        error = intent.error,
                        statusMessageRes = null
                    )
                }
            }

            AccountAccessIntent.LogoutRequested -> logout()

            AccountAccessIntent.NoticeDismissed -> updateState {
                it.copy(showNotConfiguredMessage = false)
            }
        }
    }

    private fun registerLocal() {
        val fields = uiState.value.fields
        val request = RegistrationRequest(
            firstName = fields[AuthField.FIRST_NAME].orEmpty(),
            lastName = fields[AuthField.LAST_NAME].orEmpty(),
            dateOfBirth = fields[AuthField.DATE_OF_BIRTH].orEmpty(),
            gender = fields[AuthField.GENDER].orEmpty(),
            mobileNumber = fields[AuthField.MOBILE_NUMBER].orEmpty(),
            email = fields[AuthField.EMAIL_ADDRESS].orEmpty(),
            username = fields[AuthField.USERNAME].orEmpty(),
            pin = fields[AuthField.PIN].orEmpty(),
            password = fields[AuthField.PASSWORD].orEmpty(),
            confirmPassword = fields[AuthField.CONFIRM_PASSWORD].orEmpty(),
            residentialAddress = fields[AuthField.RESIDENTIAL_ADDRESS].orEmpty(),
            permanentAddress = fields[AuthField.PERMANENT_ADDRESS].orEmpty()
        )
        updateState { it.copy(isBusy = true, error = null, statusMessageRes = null) }
        viewModelScope.launch {
            try {
                val account = authRepository.register(request)
                AppToast.showSuccess(messageRes = R.string.auth_status_registered)
                notificationMessageRepository.addMessage(
                    NotificationMessage(
                        id = "account_welcome_${UUID.randomUUID()}",
                        title = "Welcome to SpendWise, ${account.fullName}",
                        body = "Your account is ready. Import a statement or add an EMI to get started.",
                        category = NotificationCategory.INBOX,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
                updateState {
                    it.copy(
                        isBusy = false,
                        currentAccount = account,
                        fields = emptyMap(),
                        selectedLoginMethod = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_registered
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "registerLocal :: Auth failed (${exception.error})", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = authErrorFallbackRes(exception.error)
                )
                updateState { it.copy(isBusy = false, error = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "registerLocal :: Unexpected error", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.auth_error_invalid_credentials
                )
                updateState { it.copy(isBusy = false, error = AuthError.InvalidCredentials) }
            }
        }
    }

    private fun loginLocal() {
        val method = uiState.value.selectedLoginMethod
        if (method == null || method !in LOCAL_METHODS) {
            AppToast.showError(
                messageRes = authErrorFallbackRes(AuthError.MissingRequiredFields)
            )
            updateState { it.copy(error = AuthError.MissingRequiredFields) }
            return
        }
        val [identityType, identityField] = when (method) {
            LoginMethod.MOBILE_OTP, LoginMethod.MOBILE_PIN, LoginMethod.MOBILE_PASSWORD ->
                LocalLoginIdentityType.MOBILE to AuthField.MOBILE_NUMBER
            LoginMethod.EMAIL_OTP, LoginMethod.EMAIL_PIN, LoginMethod.EMAIL_PASSWORD ->
                LocalLoginIdentityType.EMAIL to AuthField.EMAIL_ADDRESS
            LoginMethod.USERNAME_OTP, LoginMethod.USERNAME_PIN, LoginMethod.USERNAME_PASSWORD ->
                LocalLoginIdentityType.USERNAME to AuthField.USERNAME
            else -> return
        }
        val [credentialType, secretField] = when (method) {
            LoginMethod.MOBILE_OTP, LoginMethod.EMAIL_OTP, LoginMethod.USERNAME_OTP ->
                LocalLoginCredentialType.OTP to AuthField.OTP
            LoginMethod.MOBILE_PIN, LoginMethod.EMAIL_PIN, LoginMethod.USERNAME_PIN ->
                LocalLoginCredentialType.PIN to AuthField.PIN
            else -> LocalLoginCredentialType.PASSWORD to AuthField.PASSWORD
        }
        val identity = uiState.value.fields[identityField].orEmpty()
        val secret = uiState.value.fields[secretField].orEmpty()

        updateState { it.copy(isBusy = true, error = null, statusMessageRes = null) }
        viewModelScope.launch {
            try {
                val account = authRepository.loginWithLocal(
                    identityType = identityType,
                    credentialType = credentialType,
                    identity = identity,
                    secret = secret
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_logged_in)
                updateState {
                    it.copy(
                        isBusy = false,
                        currentAccount = account,
                        fields = emptyMap(),
                        selectedLoginMethod = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_logged_in
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "loginLocal :: Auth failed (${exception.error})", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = authErrorFallbackRes(exception.error)
                )
                updateState { it.copy(isBusy = false, error = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "loginLocal :: Unexpected error", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.auth_error_invalid_credentials
                )
                updateState { it.copy(isBusy = false, error = AuthError.InvalidCredentials) }
            }
        }
    }

    private fun completeGoogleSignIn(accessToken: String) {
        updateState { it.copy(isBusy = true, error = null, statusMessageRes = null) }
        viewModelScope.launch {
            try {
                val profile = googleUserInfoClient.fetchProfile(accessToken)
                val account = authRepository.loginWithGoogle(profile.email, profile.name)
                AppToast.showSuccess(messageRes = R.string.auth_status_logged_in)
                updateState {
                    it.copy(
                        isBusy = false,
                        currentAccount = account,
                        fields = emptyMap(),
                        selectedLoginMethod = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_logged_in
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "completeGoogleSignIn :: Auth failed (${exception.error})", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = authErrorFallbackRes(exception.error)
                )
                updateState { it.copy(isBusy = false, error = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "completeGoogleSignIn :: Unexpected error", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.auth_error_google_failed
                )
                updateState { it.copy(isBusy = false, error = AuthError.GoogleSignInFailed) }
            }
        }
    }

    private fun completeFacebookSignIn(accessToken: String) {
        updateState { it.copy(isBusy = true, error = null, statusMessageRes = null) }
        viewModelScope.launch {
            try {
                val profile = facebookUserInfoClient.fetchProfile(accessToken)
                val account = authRepository.loginWithFacebook(
                    facebookUserId = profile.id,
                    email = profile.email,
                    displayName = profile.name
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_logged_in)
                updateState {
                    it.copy(
                        isBusy = false,
                        currentAccount = account,
                        fields = emptyMap(),
                        selectedLoginMethod = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_logged_in
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "completeFacebookSignIn :: Auth failed (${exception.error})", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = authErrorFallbackRes(exception.error)
                )
                updateState { it.copy(isBusy = false, error = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "completeFacebookSignIn :: Unexpected error", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.auth_error_facebook_failed
                )
                updateState { it.copy(isBusy = false, error = AuthError.FacebookSignInFailed) }
            }
        }
    }

    private fun logout() {
        updateState { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            authRepository.logout()
            AppToast.showSuccess(messageRes = R.string.auth_status_logged_out)
            updateState {
                it.copy(
                    isBusy = false,
                    currentAccount = null,
                    mode = AccountAccessMode.LOGIN,
                    selectedLoginMethod = LoginMethod.EMAIL_PASSWORD,
                    fields = emptyMap(),
                    error = null,
                    statusMessageRes = R.string.auth_status_logged_out
                )
            }
        }
    }

    private fun authErrorFallbackRes(error: AuthError): Int = when (error) {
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

    private companion object {
        const val TAG = "ACCOUNT ACCESS VM"
        val LOCAL_METHODS = setOf(
            LoginMethod.MOBILE_OTP,
            LoginMethod.MOBILE_PIN,
            LoginMethod.MOBILE_PASSWORD,
            LoginMethod.EMAIL_OTP,
            LoginMethod.EMAIL_PIN,
            LoginMethod.EMAIL_PASSWORD,
            LoginMethod.USERNAME_OTP,
            LoginMethod.USERNAME_PIN,
            LoginMethod.USERNAME_PASSWORD
        )
        val UNAVAILABLE_EXTERNAL_METHODS = setOf(
            LoginMethod.FINGERPRINT,
            LoginMethod.X,
            LoginMethod.MICROSOFT,
            LoginMethod.GITHUB
        )
    }
}
