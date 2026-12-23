package com.example.finvault.domain.model

import kotlinx.coroutines.flow.Flow

enum class AuthProvider {
    LOCAL,
    GOOGLE,
    FACEBOOK
}

data class UserAccount(
    val id: String,
    val firstName: String,
    val lastName: String,
    val fullName: String,
    val email: String,
    val mobileNumber: String,
    val username: String,
    val dateOfBirth: String,
    val gender: String,
    val residentialAddress: String,
    val permanentAddress: String,
    val provider: AuthProvider,
    val hasPin: Boolean,
    val hasPassword: Boolean
)

data class RegistrationRequest(
    val firstName: String,
    val lastName: String,
    val dateOfBirth: String,
    val gender: String,
    val mobileNumber: String,
    val email: String,
    val username: String,
    val pin: String,
    val password: String,
    val confirmPassword: String,
    val residentialAddress: String,
    val permanentAddress: String
)

enum class LocalLoginIdentityType {
    EMAIL,
    MOBILE,
    USERNAME
}

enum class LocalLoginCredentialType {
    PASSWORD,
    PIN,
    OTP
}

sealed class AuthError(val defaultMessage: String) {
    data object MissingRequiredFields : AuthError("Please fill in your required details.")
    data object InvalidEmail : AuthError("Enter a valid email address.")
    data object PasswordTooShort : AuthError("Password must be at least 6 characters long.")
    data object PasswordsDoNotMatch : AuthError("Password and Confirm password do not match.")
    data object InvalidPin : AuthError("PIN must be 4 to 6 digits.")
    data object AccountAlreadyExists : AuthError("An account with these details already exists.")
    data object AccountNotFound : AuthError("No account found for those details. Please register first.")
    data object InvalidCredentials : AuthError("Incorrect password or PIN. Please try again.")
    data object CurrentPasswordIncorrect : AuthError("Current password is incorrect.")
    data object OtpNotAvailableOffline : AuthError("OTP login is not available offline. Use Password or PIN instead.")
    data object PinNotSet : AuthError("No PIN is set on this account. Please sign in with your password.")
    data object GoogleNotConfigured : AuthError("Google sign-in is not configured for this build yet.")
    data object GoogleSignInFailed : AuthError("Google sign-in failed. Please try again.")
    data object FacebookNotConfigured : AuthError("Facebook login is not configured for this build yet.")
    data object FacebookSignInFailed : AuthError("Facebook sign-in failed. Please try again.")
    data object ExternalProviderUnavailable : AuthError("This sign-in method isn't configured yet.")
    data object InvalidOtp : AuthError("Invalid verification code. Please check and try again.")
    data object OtpExpired : AuthError("Verification code has expired. Please request a new one.")
    data object OtpTooManyAttempts : AuthError("Too many incorrect attempts. Please request a new code.")
    data object InvalidResetLink : AuthError("This reset link is invalid or has expired.")
    data object InvalidMobileNumber : AuthError("Enter a valid mobile number for the selected country.")
}

enum class PasswordResetChannel {
    EMAIL,
    SMS
}

/**
 * Result returned when initiating a password reset challenge.
 * In production backends, [devPreviewCode] and [devResetLink] should always be null.
 */
data class PasswordResetChallenge(
    val channel: PasswordResetChannel,
    val destination: String,
    val expiresAtMillis: Long,
    val devPreviewCode: String? = null,
    val devResetLink: String? = null
)

class AuthException(
    val error: AuthError,
    message: String = error.defaultMessage,
    cause: Throwable? = null
) : Exception(message, cause)

interface AuthRepository {
    val currentAccount: Flow<UserAccount?>

    suspend fun register(request: RegistrationRequest): UserAccount

    suspend fun loginWithLocal(
        identityType: LocalLoginIdentityType,
        credentialType: LocalLoginCredentialType,
        identity: String,
        secret: String
    ): UserAccount

    suspend fun loginWithGoogle(email: String, displayName: String?): UserAccount

    suspend fun loginWithFacebook(
        facebookUserId: String,
        email: String?,
        displayName: String?
    ): UserAccount

    suspend fun verifyCurrentAccountPassword(password: String): Boolean

    suspend fun hasLocalAccount(): Boolean

    suspend fun loginWithBiometric(): UserAccount

    suspend fun resetPasswordWithPin(
        identityType: LocalLoginIdentityType,
        identity: String,
        pin: String,
        newPassword: String,
        confirmPassword: String
    )

    suspend fun resetPasswordWithBiometric(
        identityType: LocalLoginIdentityType,
        identity: String,
        newPassword: String,
        confirmPassword: String
    )

    suspend fun requestPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String
    ): PasswordResetChallenge

    suspend fun verifyPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String,
        otp: String
    ): String

    suspend fun requestPasswordResetLink(email: String): PasswordResetChallenge

    suspend fun validatePasswordResetToken(token: String): Boolean

    suspend fun resetPasswordWithToken(
        token: String,
        newPassword: String,
        confirmPassword: String
    )

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    )

    suspend fun logout()
}
