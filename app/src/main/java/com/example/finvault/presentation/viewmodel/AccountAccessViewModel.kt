package com.example.finvault.presentation.viewmodel

import com.example.finvault.presentation.screens.AccountAccessEffect
import com.example.finvault.presentation.screens.AccountAccessIntent
import com.example.finvault.presentation.screens.AccountAccessMode
import com.example.finvault.presentation.screens.AccountAccessUiState
import com.example.finvault.presentation.screens.AuthField
import com.example.finvault.presentation.screens.LoginMethod
import com.example.finvault.presentation.screens.PasswordResetMode
import com.example.finvault.presentation.screens.PasswordResetStep
import com.example.finvault.presentation.screens.PasswordResetUiState

import androidx.lifecycle.viewModelScope
import com.example.finvault.R
import com.example.finvault.presentation.utils.AppLog
import com.example.finvault.presentation.utils.AppToast
import com.example.finvault.data.remote.FacebookUserInfoClient
import com.example.finvault.data.remote.GoogleUserInfoClient
import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthException
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.presentation.utils.CountryDialCodes
import com.example.finvault.domain.model.LocalLoginCredentialType
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.NotificationCategory
import com.example.finvault.domain.model.NotificationMessage
import com.example.finvault.domain.model.NotificationMessageRepository
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.RegistrationRequest
import dagger.hilt.android.lifecycle.HiltViewModel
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
                val hasLocal = authRepository.hasLocalAccount()
                updateState { state ->
                    val signedOutFromActive = account == null && state.currentAccount != null
                    if (signedOutFromActive) {
                        state.copy(
                            currentAccount = null,
                            hasLocalAccount = hasLocal,
                            mode = AccountAccessMode.LOGIN,
                            selectedLoginMethod = LoginMethod.EMAIL_PASSWORD,
                            selectedCountry = CountryDialCodes.DEFAULT,
                            fields = emptyMap(),
                            error = null,
                            statusMessageRes = R.string.auth_status_logged_out
                        )
                    } else {
                        state.copy(
                            currentAccount = account,
                            hasLocalAccount = hasLocal
                        )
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
                    selectedCountry = CountryDialCodes.DEFAULT,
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

            is AccountAccessIntent.CountrySelected -> updateState { state ->
                val trimmedFields = state.fields[AuthField.MOBILE_NUMBER]?.let { existing ->
                    state.fields + (
                        AuthField.MOBILE_NUMBER to CountryDialCodes.sanitizeLocalDigits(
                            intent.country,
                            existing
                        )
                        )
                } ?: state.fields
                val trimmedReset = if (state.passwordReset.channel == PasswordResetChannel.SMS) {
                    state.passwordReset.copy(
                        destination = CountryDialCodes.sanitizeLocalDigits(
                            intent.country,
                            state.passwordReset.destination
                        ),
                        error = null
                    )
                } else {
                    state.passwordReset
                }
                state.copy(
                    selectedCountry = intent.country,
                    fields = trimmedFields,
                    passwordReset = trimmedReset,
                    error = null
                )
            }

            is AccountAccessIntent.FieldChanged -> updateState { state ->
                if (intent.field == AuthField.MOBILE_NUMBER) {
                    if (intent.value.trim().startsWith("+")) {
                        val [country, localNumber] = CountryDialCodes.splitStoredNumber(intent.value)
                        val clamped = CountryDialCodes.sanitizeLocalDigits(country, localNumber)
                        state.copy(
                            selectedCountry = country,
                            fields = state.fields + (intent.field to clamped),
                            error = null
                        )
                    } else {
                        val clamped = CountryDialCodes.sanitizeLocalDigits(
                            state.selectedCountry,
                            intent.value
                        )
                        state.copy(
                            fields = state.fields + (intent.field to clamped),
                            error = null
                        )
                    }
                } else {
                    state.copy(
                        fields = state.fields + (intent.field to intent.value),
                        error = null
                    )
                }
            }

            AccountAccessIntent.SubmitRequested -> {
                if (uiState.value.mode == AccountAccessMode.REGISTER) {
                    registerLocal()
                } else {
                    loginLocal()
                }
            }

            AccountAccessIntent.OpenBiometricLoginClicked -> updateState {
                it.copy(showBiometricLoginScreen = true, error = null)
            }

            AccountAccessIntent.CloseBiometricLoginClicked -> updateState {
                it.copy(showBiometricLoginScreen = false, error = null)
            }

            AccountAccessIntent.BiometricAuthenticated -> loginWithBiometric()

            AccountAccessIntent.ForgotPasswordClicked -> updateState { state ->
                val isMobile = state.selectedLoginMethod in MOBILE_METHODS
                val prefilledChannel = if (isMobile) PasswordResetChannel.SMS else PasswordResetChannel.EMAIL
                val prefilledDestination = if (isMobile) {
                    state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                } else {
                    state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                }
                state.copy(
                    error = null,
                    statusMessageRes = null,
                    passwordReset = PasswordResetUiState(
                        step = PasswordResetStep.REQUEST,
                        mode = PasswordResetMode.OTP,
                        channel = prefilledChannel,
                        destination = prefilledDestination
                    )
                )
            }

            AccountAccessIntent.ForgotPasswordDismissed -> updateState {
                it.copy(showForgotPasswordDialog = false, forgotPasswordError = null)
            }

            AccountAccessIntent.PasswordResetBackClicked -> updateState { state ->
                val nextReset = when (state.passwordReset.step) {
                    PasswordResetStep.VERIFY_OTP,
                    PasswordResetStep.LINK_SENT,
                    PasswordResetStep.SET_NEW_PASSWORD -> state.passwordReset.copy(
                        step = PasswordResetStep.REQUEST,
                        otpCode = "",
                        resetToken = null,
                        error = null
                    )
                    PasswordResetStep.REQUEST,
                    PasswordResetStep.NONE -> PasswordResetUiState()
                }
                state.copy(passwordReset = nextReset)
            }

            AccountAccessIntent.OpenOfflineResetDialogClicked -> updateState {
                it.copy(showForgotPasswordDialog = true, forgotPasswordError = null)
            }

            is AccountAccessIntent.PasswordResetModeSelected -> updateState {
                val nextChannel = if (intent.mode == PasswordResetMode.LINK) {
                    PasswordResetChannel.EMAIL
                } else {
                    it.passwordReset.channel
                }
                it.copy(
                    passwordReset = it.passwordReset.copy(
                        mode = intent.mode,
                        channel = nextChannel,
                        error = null
                    )
                )
            }

            is AccountAccessIntent.PasswordResetChannelSelected -> updateState { state ->
                val nextDestination = if (intent.channel == state.passwordReset.channel) {
                    state.passwordReset.destination
                } else if (intent.channel == PasswordResetChannel.SMS) {
                    CountryDialCodes.sanitizeLocalDigits(
                        state.selectedCountry,
                        state.fields[AuthField.MOBILE_NUMBER].orEmpty()
                    )
                } else {
                    state.fields[AuthField.EMAIL_ADDRESS].orEmpty()
                }
                state.copy(
                    passwordReset = state.passwordReset.copy(
                        channel = intent.channel,
                        destination = nextDestination,
                        error = null
                    )
                )
            }

            is AccountAccessIntent.PasswordResetDestinationChanged -> updateState { state ->
                if (state.passwordReset.channel == PasswordResetChannel.SMS) {
                    if (intent.value.trim().startsWith("+")) {
                        val [country, localNumber] = CountryDialCodes.splitStoredNumber(intent.value)
                        val clamped = CountryDialCodes.sanitizeLocalDigits(country, localNumber)
                        state.copy(
                            selectedCountry = country,
                            passwordReset = state.passwordReset.copy(
                                destination = clamped,
                                error = null
                            )
                        )
                    } else {
                        val clamped = CountryDialCodes.sanitizeLocalDigits(
                            state.selectedCountry,
                            intent.value
                        )
                        state.copy(
                            passwordReset = state.passwordReset.copy(
                                destination = clamped,
                                error = null
                            )
                        )
                    }
                } else {
                    state.copy(
                        passwordReset = state.passwordReset.copy(
                            destination = intent.value,
                            error = null
                        )
                    )
                }
            }

            is AccountAccessIntent.PasswordResetOtpChanged -> updateState { state ->
                val digitsOnly = intent.value.filter(Char::isDigit).take(OTP_LENGTH)
                state.copy(
                    passwordReset = state.passwordReset.copy(
                        otpCode = digitsOnly,
                        error = null
                    )
                )
            }

            AccountAccessIntent.SendPasswordResetOtpRequested -> sendPasswordResetOtp()

            AccountAccessIntent.VerifyPasswordResetOtpRequested -> verifyPasswordResetOtp()

            AccountAccessIntent.SendPasswordResetLinkRequested -> sendPasswordResetLink()

            is AccountAccessIntent.PasswordResetLinkOpened -> openPasswordResetLink(intent.token)

            is AccountAccessIntent.SaveNewPasswordRequested -> saveNewPassword(intent)

            is AccountAccessIntent.ResetPasswordWithPinRequested -> resetPasswordWithPin(intent)

            is AccountAccessIntent.ResetPasswordWithBiometricRequested -> resetPasswordWithBiometric(intent)

            AccountAccessIntent.ChangePasswordClicked -> updateState {
                it.copy(showChangePasswordDialog = true, changePasswordError = null)
            }

            AccountAccessIntent.ChangePasswordDismissed -> updateState {
                it.copy(showChangePasswordDialog = false, changePasswordError = null)
            }

            is AccountAccessIntent.ChangePasswordRequested -> changePassword(intent)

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
        val stateSnapshot = uiState.value
        val fields = stateSnapshot.fields
        val rawMobile = fields[AuthField.MOBILE_NUMBER].orEmpty()
        if (rawMobile.isNotBlank() &&
            !CountryDialCodes.isValidLocalNumber(stateSnapshot.selectedCountry, rawMobile)
        ) {
            AppToast.showError(messageRes = R.string.auth_error_invalid_mobile)
            updateState { it.copy(error = AuthError.InvalidMobileNumber) }
            return
        }
        val request = RegistrationRequest(
            firstName = fields[AuthField.FIRST_NAME].orEmpty(),
            lastName = fields[AuthField.LAST_NAME].orEmpty(),
            dateOfBirth = fields[AuthField.DATE_OF_BIRTH].orEmpty(),
            gender = fields[AuthField.GENDER].orEmpty(),
            mobileNumber = CountryDialCodes.formatFullNumber(
                stateSnapshot.selectedCountry,
                rawMobile
            ),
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
                val [prefilledCountry, prefilledMobile] = CountryDialCodes.splitStoredNumber(
                    account.mobileNumber
                )
                val prefilledFields = buildMap {
                    if (account.email.isNotBlank()) put(AuthField.EMAIL_ADDRESS, account.email)
                    if (account.username.isNotBlank()) put(AuthField.USERNAME, account.username)
                    if (prefilledMobile.isNotBlank()) put(AuthField.MOBILE_NUMBER, prefilledMobile)
                }
                val preferredLoginMethod = when {
                    account.email.isNotBlank() -> LoginMethod.EMAIL_PASSWORD
                    account.username.isNotBlank() -> LoginMethod.USERNAME_PASSWORD
                    prefilledMobile.isNotBlank() -> LoginMethod.MOBILE_PASSWORD
                    else -> LoginMethod.EMAIL_PASSWORD
                }
                AppToast.showSuccess(messageRes = R.string.auth_status_registered)
                updateState {
                    it.copy(
                        mode = AccountAccessMode.LOGIN,
                        isBusy = false,
                        currentAccount = null,
                        hasLocalAccount = true,
                        selectedCountry = prefilledCountry,
                        fields = prefilledFields,
                        selectedLoginMethod = preferredLoginMethod,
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
        val rawIdentity = uiState.value.fields[identityField].orEmpty()
        if (identityType == LocalLoginIdentityType.MOBILE &&
            rawIdentity.isNotBlank() &&
            !CountryDialCodes.isValidLocalNumber(uiState.value.selectedCountry, rawIdentity)
        ) {
            AppToast.showError(messageRes = R.string.auth_error_invalid_mobile)
            updateState { it.copy(error = AuthError.InvalidMobileNumber) }
            return
        }
        val identity = if (identityType == LocalLoginIdentityType.MOBILE) {
            CountryDialCodes.formatFullNumber(uiState.value.selectedCountry, rawIdentity)
        } else {
            rawIdentity
        }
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
                notificationMessageRepository.addMessagesIfAbsent(
                    listOf(
                        NotificationMessage(
                            id = "account_welcome_${account.id}",
                            title = "Welcome to FinVault, ${account.fullName}",
                            body = "Your account is ready. Import a statement or add an EMI to get started.",
                            category = NotificationCategory.INBOX,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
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
                    selectedCountry = CountryDialCodes.DEFAULT,
                    fields = emptyMap(),
                    error = null,
                    statusMessageRes = R.string.auth_status_logged_out
                )
            }
        }
    }

    private fun loginWithBiometric() {
        updateState { it.copy(isBusy = true, error = null, statusMessageRes = null) }
        viewModelScope.launch {
            try {
                val account = authRepository.loginWithBiometric()
                notificationMessageRepository.addMessagesIfAbsent(
                    listOf(
                        NotificationMessage(
                            id = "account_welcome_${account.id}",
                            title = "Welcome to FinVault, ${account.fullName}",
                            body = "Your account is ready. Import a statement or add an EMI to get started.",
                            category = NotificationCategory.INBOX,
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_logged_in)
                updateState {
                    it.copy(
                        isBusy = false,
                        currentAccount = account,
                        hasLocalAccount = true,
                        showBiometricLoginScreen = false,
                        fields = emptyMap(),
                        selectedLoginMethod = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_logged_in
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "loginWithBiometric :: Auth failed (${exception.error})", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = authErrorFallbackRes(exception.error)
                )
                updateState { it.copy(isBusy = false, error = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "loginWithBiometric :: Unexpected error", exception)
                AppToast.showError(
                    message = exception.message,
                    messageRes = R.string.auth_error_invalid_credentials
                )
                updateState { it.copy(isBusy = false, error = AuthError.InvalidCredentials) }
            }
        }
    }

    private fun resetPasswordWithPin(intent: AccountAccessIntent.ResetPasswordWithPinRequested) {
        if (intent.identityType == LocalLoginIdentityType.MOBILE &&
            intent.identity.isNotBlank() &&
            !CountryDialCodes.isValidLocalNumber(uiState.value.selectedCountry, intent.identity)
        ) {
            AppToast.showError(messageRes = R.string.auth_error_invalid_mobile)
            updateState { it.copy(forgotPasswordError = AuthError.InvalidMobileNumber) }
            return
        }
        updateState { it.copy(isBusy = true, forgotPasswordError = null) }
        val normalizedIdentity = if (intent.identityType == LocalLoginIdentityType.MOBILE) {
            CountryDialCodes.formatFullNumber(uiState.value.selectedCountry, intent.identity)
        } else {
            intent.identity
        }
        viewModelScope.launch {
            try {
                authRepository.resetPasswordWithPin(
                    identityType = intent.identityType,
                    identity = normalizedIdentity,
                    pin = intent.pin,
                    newPassword = intent.newPassword,
                    confirmPassword = intent.confirmPassword
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_password_reset)
                updateState {
                    it.copy(
                        isBusy = false,
                        showForgotPasswordDialog = false,
                        forgotPasswordError = null,
                        passwordReset = PasswordResetUiState(),
                        error = null,
                        statusMessageRes = R.string.auth_status_password_reset
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "resetPasswordWithPin :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState { it.copy(isBusy = false, forgotPasswordError = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "resetPasswordWithPin :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.InvalidCredentials))
                updateState { it.copy(isBusy = false, forgotPasswordError = AuthError.InvalidCredentials) }
            }
        }
    }

    private fun resetPasswordWithBiometric(
        intent: AccountAccessIntent.ResetPasswordWithBiometricRequested
    ) {
        if (intent.identityType == LocalLoginIdentityType.MOBILE &&
            intent.identity.isNotBlank() &&
            !CountryDialCodes.isValidLocalNumber(uiState.value.selectedCountry, intent.identity)
        ) {
            AppToast.showError(messageRes = R.string.auth_error_invalid_mobile)
            updateState { it.copy(forgotPasswordError = AuthError.InvalidMobileNumber) }
            return
        }
        updateState { it.copy(isBusy = true, forgotPasswordError = null) }
        val normalizedIdentity = if (intent.identityType == LocalLoginIdentityType.MOBILE) {
            CountryDialCodes.formatFullNumber(uiState.value.selectedCountry, intent.identity)
        } else {
            intent.identity
        }
        viewModelScope.launch {
            try {
                authRepository.resetPasswordWithBiometric(
                    identityType = intent.identityType,
                    identity = normalizedIdentity,
                    newPassword = intent.newPassword,
                    confirmPassword = intent.confirmPassword
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_password_reset)
                updateState {
                    it.copy(
                        isBusy = false,
                        showForgotPasswordDialog = false,
                        forgotPasswordError = null,
                        passwordReset = PasswordResetUiState(),
                        error = null,
                        statusMessageRes = R.string.auth_status_password_reset
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "resetPasswordWithBiometric :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState { it.copy(isBusy = false, forgotPasswordError = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "resetPasswordWithBiometric :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.InvalidCredentials))
                updateState { it.copy(isBusy = false, forgotPasswordError = AuthError.InvalidCredentials) }
            }
        }
    }

    private fun sendPasswordResetOtp() {
        val stateSnapshot = uiState.value
        val channel = stateSnapshot.passwordReset.channel
        val rawDestination = stateSnapshot.passwordReset.destination
        if (channel == PasswordResetChannel.SMS &&
            rawDestination.isNotBlank() &&
            !CountryDialCodes.isValidLocalNumber(stateSnapshot.selectedCountry, rawDestination)
        ) {
            AppToast.showError(messageRes = R.string.auth_error_invalid_mobile)
            updateState {
                it.copy(
                    passwordReset = it.passwordReset.copy(error = AuthError.InvalidMobileNumber)
                )
            }
            return
        }
        val destination = if (channel == PasswordResetChannel.SMS) {
            CountryDialCodes.formatFullNumber(stateSnapshot.selectedCountry, rawDestination)
        } else {
            rawDestination.trim()
        }
        updateState {
            it.copy(
                isBusy = true,
                passwordReset = it.passwordReset.copy(error = null)
            )
        }
        viewModelScope.launch {
            try {
                val challenge = authRepository.requestPasswordResetOtp(
                    channel = channel,
                    destination = destination
                )
                challenge.devPreviewCode?.let { code ->
                    sendEffect(AccountAccessEffect.ShowDevOtpNotification(code))
                }
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(
                            step = PasswordResetStep.VERIFY_OTP,
                            destination = challenge.destination,
                            otpCode = "",
                            devPreviewCode = challenge.devPreviewCode,
                            devResetLink = null,
                            expiresAtMillis = challenge.expiresAtMillis,
                            error = null
                        )
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "sendPasswordResetOtp :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = exception.error)
                    )
                }
            } catch (exception: Exception) {
                AppLog.e(TAG, "sendPasswordResetOtp :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.AccountNotFound))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = AuthError.AccountNotFound)
                    )
                }
            }
        }
    }

    private fun verifyPasswordResetOtp() {
        val resetState = uiState.value.passwordReset
        updateState {
            it.copy(
                isBusy = true,
                passwordReset = it.passwordReset.copy(error = null)
            )
        }
        viewModelScope.launch {
            try {
                val token = authRepository.verifyPasswordResetOtp(
                    channel = resetState.channel,
                    destination = resetState.destination,
                    otp = resetState.otpCode
                )
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(
                            step = PasswordResetStep.SET_NEW_PASSWORD,
                            resetToken = token,
                            otpCode = "",
                            devPreviewCode = null,
                            error = null
                        )
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "verifyPasswordResetOtp :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = exception.error)
                    )
                }
            } catch (exception: Exception) {
                AppLog.e(TAG, "verifyPasswordResetOtp :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.InvalidOtp))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = AuthError.InvalidOtp)
                    )
                }
            }
        }
    }

    private fun sendPasswordResetLink() {
        val email = uiState.value.passwordReset.destination.trim()
        updateState {
            it.copy(
                isBusy = true,
                passwordReset = it.passwordReset.copy(error = null)
            )
        }
        viewModelScope.launch {
            try {
                val challenge = authRepository.requestPasswordResetLink(email)
                challenge.devResetLink?.let { link ->
                    sendEffect(AccountAccessEffect.ShowDevResetLinkNotification(link))
                }
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(
                            step = PasswordResetStep.LINK_SENT,
                            mode = PasswordResetMode.LINK,
                            channel = PasswordResetChannel.EMAIL,
                            destination = challenge.destination,
                            devResetLink = challenge.devResetLink,
                            devPreviewCode = null,
                            expiresAtMillis = challenge.expiresAtMillis,
                            error = null
                        )
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "sendPasswordResetLink :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = exception.error)
                    )
                }
            } catch (exception: Exception) {
                AppLog.e(TAG, "sendPasswordResetLink :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.AccountNotFound))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = AuthError.AccountNotFound)
                    )
                }
            }
        }
    }

    private fun openPasswordResetLink(rawToken: String) {
        val token = rawToken.trim()
        updateState { it.copy(isBusy = true, error = null) }
        viewModelScope.launch {
            val isValid = authRepository.validatePasswordResetToken(token)
            if (isValid) {
                updateState {
                    it.copy(
                        isBusy = false,
                        mode = AccountAccessMode.LOGIN,
                        error = null,
                        passwordReset = it.passwordReset.copy(
                            step = PasswordResetStep.SET_NEW_PASSWORD,
                            resetToken = token,
                            devResetLink = null,
                            error = null
                        )
                    )
                }
            } else {
                AppToast.showError(messageRes = R.string.auth_error_invalid_reset_link)
                updateState {
                    it.copy(
                        isBusy = false,
                        mode = AccountAccessMode.LOGIN,
                        error = AuthError.InvalidResetLink,
                        passwordReset = PasswordResetUiState(
                            step = PasswordResetStep.REQUEST,
                            mode = PasswordResetMode.LINK,
                            error = AuthError.InvalidResetLink
                        )
                    )
                }
            }
        }
    }

    private fun saveNewPassword(intent: AccountAccessIntent.SaveNewPasswordRequested) {
        val resetState = uiState.value.passwordReset
        val token = resetState.resetToken.orEmpty()
        updateState {
            it.copy(
                isBusy = true,
                passwordReset = it.passwordReset.copy(error = null)
            )
        }
        viewModelScope.launch {
            try {
                authRepository.resetPasswordWithToken(
                    token = token,
                    newPassword = intent.newPassword,
                    confirmPassword = intent.confirmPassword
                )
                val [prefilledCountry, prefilledFields, prefilledMethod] =
                    prefillLoginAfterReset(resetState.channel, resetState.destination)
                AppToast.showSuccess(messageRes = R.string.auth_status_password_reset)
                updateState {
                    it.copy(
                        isBusy = false,
                        mode = AccountAccessMode.LOGIN,
                        selectedCountry = prefilledCountry ?: it.selectedCountry,
                        fields = if (prefilledFields.isNotEmpty()) prefilledFields else it.fields,
                        selectedLoginMethod = prefilledMethod ?: it.selectedLoginMethod,
                        passwordReset = PasswordResetUiState(),
                        error = null,
                        statusMessageRes = R.string.auth_status_password_reset
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "saveNewPassword :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = exception.error)
                    )
                }
            } catch (exception: Exception) {
                AppLog.e(TAG, "saveNewPassword :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.InvalidResetLink))
                updateState {
                    it.copy(
                        isBusy = false,
                        passwordReset = it.passwordReset.copy(error = AuthError.InvalidResetLink)
                    )
                }
            }
        }
    }

    private fun prefillLoginAfterReset(
        channel: PasswordResetChannel,
        destination: String
    ): Triple<com.example.finvault.presentation.utils.CountryDialCode?, Map<AuthField, String>, LoginMethod?> {
        val trimmed = destination.trim()
        if (trimmed.isEmpty()) return Triple(null, emptyMap(), null)
        return when (channel) {
            PasswordResetChannel.EMAIL -> Triple(
                null,
                mapOf(AuthField.EMAIL_ADDRESS to trimmed),
                LoginMethod.EMAIL_PASSWORD
            )
            PasswordResetChannel.SMS -> {
                val [country, localNumber] = CountryDialCodes.splitStoredNumber(trimmed)
                Triple(
                    country,
                    mapOf(AuthField.MOBILE_NUMBER to localNumber),
                    LoginMethod.MOBILE_PASSWORD
                )
            }
        }
    }

    private fun changePassword(intent: AccountAccessIntent.ChangePasswordRequested) {
        updateState { it.copy(isBusy = true, changePasswordError = null) }
        viewModelScope.launch {
            try {
                authRepository.changePassword(
                    currentPassword = intent.currentPassword,
                    newPassword = intent.newPassword,
                    confirmPassword = intent.confirmPassword
                )
                AppToast.showSuccess(messageRes = R.string.auth_status_password_changed)
                updateState {
                    it.copy(
                        isBusy = false,
                        showChangePasswordDialog = false,
                        changePasswordError = null,
                        error = null,
                        statusMessageRes = R.string.auth_status_password_changed
                    )
                }
            } catch (exception: AuthException) {
                AppLog.e(TAG, "changePassword :: Failed (${exception.error})", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(exception.error))
                updateState { it.copy(isBusy = false, changePasswordError = exception.error) }
            } catch (exception: Exception) {
                AppLog.e(TAG, "changePassword :: Unexpected error", exception)
                AppToast.showError(messageRes = authErrorFallbackRes(AuthError.CurrentPasswordIncorrect))
                updateState {
                    it.copy(isBusy = false, changePasswordError = AuthError.CurrentPasswordIncorrect)
                }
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

    private companion object {
        const val TAG = "ACCOUNT ACCESS VM"
        const val OTP_LENGTH = 6
        val MOBILE_METHODS = setOf(
            LoginMethod.MOBILE_OTP,
            LoginMethod.MOBILE_PIN,
            LoginMethod.MOBILE_PASSWORD
        )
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
            LoginMethod.X,
            LoginMethod.MICROSOFT,
            LoginMethod.GITHUB
        )
    }
}
