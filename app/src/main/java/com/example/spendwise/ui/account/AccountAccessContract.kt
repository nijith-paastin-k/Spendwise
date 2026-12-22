package com.example.spendwise.ui.account

import androidx.annotation.StringRes
import com.example.spendwise.R
import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.UserAccount

enum class AccountAccessMode {
    LOGIN,
    REGISTER
}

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
    val fields: Map<AuthField, String> = emptyMap(),
    val currentAccount: UserAccount? = null,
    val isBusy: Boolean = false,
    val error: AuthError? = null,
    @StringRes val statusMessageRes: Int? = null,
    val showNotConfiguredMessage: Boolean = false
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
    data class FieldChanged(val field: AuthField, val value: String) : AccountAccessIntent
    data object SubmitRequested : AccountAccessIntent
    data class GoogleAuthorized(val accessToken: String) : AccountAccessIntent
    data object GoogleAuthCancelled : AccountAccessIntent
    data class GoogleAuthError(val error: AuthError) : AccountAccessIntent
    data class FacebookAuthorized(val accessToken: String) : AccountAccessIntent
    data object FacebookAuthCancelled : AccountAccessIntent
    data class FacebookAuthError(val error: AuthError) : AccountAccessIntent
    data object LogoutRequested : AccountAccessIntent
    data object NoticeDismissed : AccountAccessIntent
}

sealed interface AccountAccessEffect
