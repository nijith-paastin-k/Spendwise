package com.example.finvault.presentation.utils

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.finvault.domain.model.AuthError
import com.example.finvault.domain.model.AuthException
import com.example.finvault.domain.model.AuthProvider
import com.example.finvault.domain.model.AuthRepository
import com.example.finvault.domain.model.LocalLoginCredentialType
import com.example.finvault.domain.model.LocalLoginIdentityType
import com.example.finvault.domain.model.PasswordResetChallenge
import com.example.finvault.domain.model.PasswordResetChannel
import com.example.finvault.domain.model.RegistrationRequest
import com.example.finvault.domain.model.UserAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.authDataStore by preferencesDataStore(name = "auth_store")

@Singleton
class LocalAuthDataStore @Inject constructor(
    @ApplicationContext context: Context
) : AuthRepository {
    private val dataStore = context.authDataStore

    override val currentAccount: Flow<UserAccount?> = dataStore.data.map { preferences ->
        val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY] ?: return@map null
        val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
        records.firstOrNull { it.id == activeId }?.toDomain()
    }

    override suspend fun register(request: RegistrationRequest): UserAccount =
        withContext(Dispatchers.IO) {
            val firstName = request.firstName.trim()
            val lastName = request.lastName.trim()
            val email = request.email.trim().lowercase()
            val mobile = request.mobileNumber.trim()
            val username = request.username.trim().ifEmpty {
                email.substringBefore("@").takeIf { email.isNotEmpty() }.orEmpty()
            }
            val pin = request.pin.trim()
            val password = request.password
            val confirmPassword = request.confirmPassword

            if (firstName.isEmpty() || (email.isEmpty() && mobile.isEmpty() && username.isEmpty())) {
                throw AuthException(AuthError.MissingRequiredFields)
            }
            if (email.isNotEmpty() && !EMAIL_REGEX.matches(email)) {
                throw AuthException(AuthError.InvalidEmail)
            }
            if (password.length < MIN_PASSWORD_LENGTH) {
                throw AuthException(AuthError.PasswordTooShort)
            }
            if (password != confirmPassword) {
                throw AuthException(AuthError.PasswordsDoNotMatch)
            }
            if (pin.isNotEmpty() && !PIN_REGEX.matches(pin)) {
                throw AuthException(AuthError.InvalidPin)
            }

            val passwordHash = PasswordHasher.hash(password)
            val pinHash = pin.takeIf { it.isNotEmpty() }?.let(PasswordHasher::hash)

            var created: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
                val duplicate = records.any { existing ->
                    (email.isNotEmpty() && existing.email.equals(email, ignoreCase = true)) ||
                        (mobile.isNotEmpty() && CountryDialCodes.matchesMobileNumber(existing.mobileNumber, mobile)) ||
                        (username.isNotEmpty() && existing.username.equals(username, ignoreCase = true))
                }
                if (duplicate) {
                    throw AuthException(AuthError.AccountAlreadyExists)
                }

                val account = StoredAccount(
                    id = UUID.randomUUID().toString(),
                    firstName = firstName,
                    lastName = lastName,
                    email = email,
                    mobileNumber = mobile,
                    username = username,
                    dateOfBirth = request.dateOfBirth.trim(),
                    gender = request.gender.trim(),
                    residentialAddress = request.residentialAddress.trim(),
                    permanentAddress = request.permanentAddress.trim(),
                    provider = AuthProvider.LOCAL,
                    passwordHash = passwordHash,
                    pinHash = pinHash
                )
                records.add(account)
                preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
                preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
                created = account
            }
            created?.toDomain() ?: throw AuthException(AuthError.MissingRequiredFields)
        }

    override suspend fun loginWithLocal(
        identityType: LocalLoginIdentityType,
        credentialType: LocalLoginCredentialType,
        identity: String,
        secret: String
    ): UserAccount = withContext(Dispatchers.IO) {
        if (credentialType == LocalLoginCredentialType.OTP) {
            throw AuthException(AuthError.OtpNotAvailableOffline)
        }
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty() || secret.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }

        var matchedAccount: StoredAccount? = null
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            val account = records.firstOrNull { record ->
                when (identityType) {
                    LocalLoginIdentityType.EMAIL ->
                        record.email.equals(normalizedIdentity, ignoreCase = true)
                    LocalLoginIdentityType.MOBILE ->
                        CountryDialCodes.matchesMobileNumber(record.mobileNumber, normalizedIdentity)
                    LocalLoginIdentityType.USERNAME ->
                        record.username.equals(normalizedIdentity, ignoreCase = true)
                }
            } ?: throw AuthException(AuthError.AccountNotFound)

            val verified = when (credentialType) {
                LocalLoginCredentialType.PASSWORD ->
                    PasswordHasher.verify(secret, account.passwordHash)
                LocalLoginCredentialType.PIN -> {
                    if (account.pinHash.isNullOrBlank()) {
                        throw AuthException(AuthError.PinNotSet)
                    }
                    PasswordHasher.verify(secret, account.pinHash)
                }
                LocalLoginCredentialType.OTP -> false
            }
            if (!verified) {
                throw AuthException(AuthError.InvalidCredentials)
            }

            preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
            preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
            matchedAccount = account
        }
        matchedAccount?.toDomain() ?: throw AuthException(AuthError.AccountNotFound)
    }

    override suspend fun loginWithGoogle(email: String, displayName: String?): UserAccount =
        withContext(Dispatchers.IO) {
            val normalizedEmail = email.trim().lowercase()
            if (normalizedEmail.isEmpty()) {
                throw AuthException(AuthError.GoogleSignInFailed)
            }

            var signedIn: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
                val existing = records.firstOrNull {
                    it.email.equals(normalizedEmail, ignoreCase = true)
                }
                val account = if (existing != null) {
                    existing
                } else {
                    val nameParts = displayName?.trim()?.split(Regex("\\s+")).orEmpty()
                    val first = nameParts.firstOrNull().orEmpty()
                        .ifEmpty { normalizedEmail.substringBefore("@") }
                    val last = nameParts.drop(1).joinToString(" ")
                    StoredAccount(
                        id = UUID.randomUUID().toString(),
                        firstName = first,
                        lastName = last,
                        email = normalizedEmail,
                        mobileNumber = "",
                        username = normalizedEmail.substringBefore("@"),
                        dateOfBirth = "",
                        gender = "",
                        residentialAddress = "",
                        permanentAddress = "",
                        provider = AuthProvider.GOOGLE,
                        passwordHash = null,
                        pinHash = null
                    ).also { records.add(it) }
                }
                preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
                preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
                signedIn = account
            }
            signedIn?.toDomain() ?: throw AuthException(AuthError.GoogleSignInFailed)
        }

    override suspend fun loginWithFacebook(
        facebookUserId: String,
        email: String?,
        displayName: String?
    ): UserAccount = withContext(Dispatchers.IO) {
        val normalizedId = facebookUserId.trim()
        val normalizedEmail = email?.trim()?.lowercase().orEmpty()
        if (normalizedId.isEmpty() && normalizedEmail.isEmpty()) {
            throw AuthException(AuthError.FacebookSignInFailed)
        }
        val fallbackUsername = if (normalizedId.isNotEmpty()) {
            "fb_$normalizedId"
        } else {
            normalizedEmail.substringBefore("@")
        }

        var signedIn: StoredAccount? = null
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val existing = records.firstOrNull { record ->
                (normalizedEmail.isNotEmpty() && record.email.equals(normalizedEmail, ignoreCase = true)) ||
                    record.username.equals(fallbackUsername, ignoreCase = true)
            }
            val account = if (existing != null) {
                existing
            } else {
                val nameParts = displayName?.trim()?.split(Regex("\\s+")).orEmpty()
                val first = nameParts.firstOrNull().orEmpty()
                    .ifEmpty { normalizedEmail.substringBefore("@").ifEmpty { "Facebook" } }
                val last = nameParts.drop(1).joinToString(" ")
                StoredAccount(
                    id = UUID.randomUUID().toString(),
                    firstName = first,
                    lastName = last,
                    email = normalizedEmail,
                    mobileNumber = "",
                    username = fallbackUsername,
                    dateOfBirth = "",
                    gender = "",
                    residentialAddress = "",
                    permanentAddress = "",
                    provider = AuthProvider.FACEBOOK,
                    passwordHash = null,
                    pinHash = null
                ).also { records.add(it) }
            }
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
            preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
            signedIn = account
        }
        signedIn?.toDomain() ?: throw AuthException(AuthError.FacebookSignInFailed)
    }

    override suspend fun verifyCurrentAccountPassword(password: String): Boolean =
        withContext(Dispatchers.IO) {
            if (password.isEmpty()) return@withContext false
            val preferences = dataStore.data.first()
            val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY] ?: return@withContext false
            val account = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                .firstOrNull { it.id == activeId }
                ?: return@withContext false
            val storedHash = account.passwordHash ?: return@withContext false
            PasswordHasher.verify(password, storedHash)
        }

    override suspend fun hasLocalAccount(): Boolean =
        withContext(Dispatchers.IO) {
            val preferences = dataStore.data.first()
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            records.any { it.provider == AuthProvider.LOCAL }
        }

    override suspend fun loginWithBiometric(): UserAccount =
        withContext(Dispatchers.IO) {
            var matched: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                val lastId = preferences[LAST_LOCAL_ACCOUNT_ID_KEY]
                val account = records.firstOrNull { it.id == lastId && it.provider == AuthProvider.LOCAL }
                    ?: records.lastOrNull { it.provider == AuthProvider.LOCAL }
                    ?: throw AuthException(AuthError.AccountNotFound)
                preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
                preferences[LAST_LOCAL_ACCOUNT_ID_KEY] = account.id
                matched = account
            }
            matched?.toDomain() ?: throw AuthException(AuthError.AccountNotFound)
        }

    override suspend fun resetPasswordWithPin(
        identityType: LocalLoginIdentityType,
        identity: String,
        pin: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty() || pin.trim().isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { record -> matchesIdentity(record, identityType, normalizedIdentity) }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            val account = records[index]
            if (account.pinHash.isNullOrBlank()) throw AuthException(AuthError.PinNotSet)
            if (!PasswordHasher.verify(pin.trim(), account.pinHash)) {
                throw AuthException(AuthError.InvalidCredentials)
            }
            records[index] = account.copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    override suspend fun resetPasswordWithBiometric(
        identityType: LocalLoginIdentityType,
        identity: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val normalizedIdentity = identity.trim()
        if (normalizedIdentity.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { record -> matchesIdentity(record, identityType, normalizedIdentity) }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            records[index] = records[index].copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    override suspend fun requestPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String
    ): PasswordResetChallenge = withContext(Dispatchers.IO) {
        val normalized = normalizeResetDestination(channel, destination)
        val otp = generateOtpCode()
        val otpHash = PasswordHasher.hash(otp)
        val expiresAt = System.currentTimeMillis() + RESET_CHALLENGE_TTL_MILLIS

        dataStore.edit { preferences ->
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
            val identityType = when (channel) {
                PasswordResetChannel.EMAIL -> LocalLoginIdentityType.EMAIL
                PasswordResetChannel.SMS -> LocalLoginIdentityType.MOBILE
            }
            val account = records.firstOrNull { matchesIdentity(it, identityType, normalized) }
                ?: throw AuthException(AuthError.AccountNotFound)
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filterNot { it.accountId == account.id && it.kind == RESET_KIND_OTP }
                .toMutableList()
            challenges.add(
                StoredResetChallenge(
                    id = UUID.randomUUID().toString(),
                    accountId = account.id,
                    kind = RESET_KIND_OTP,
                    channel = channel,
                    destination = normalized,
                    secretHash = otpHash,
                    expiresAtMillis = expiresAt,
                    attempts = 0
                )
            )
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        PasswordResetChallenge(
            channel = channel,
            destination = normalized,
            expiresAtMillis = expiresAt,
            devPreviewCode = otp
        )
    }

    override suspend fun verifyPasswordResetOtp(
        channel: PasswordResetChannel,
        destination: String,
        otp: String
    ): String = withContext(Dispatchers.IO) {
        val normalized = normalizeResetDestination(channel, destination)
        val cleanedOtp = otp.trim()
        if (!OTP_REGEX.matches(cleanedOtp)) {
            throw AuthException(AuthError.InvalidOtp)
        }
        val now = System.currentTimeMillis()
        val resetToken = generateResetToken()
        val resetTokenHash = PasswordHasher.hash(resetToken)
        var failureToThrow: AuthError? = null

        dataStore.edit { preferences ->
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filter { it.expiresAtMillis > now }
                .toMutableList()
            val index = challenges.indexOfFirst {
                it.kind == RESET_KIND_OTP &&
                    it.channel == channel &&
                    destinationMatches(channel, it.destination, normalized)
            }
            if (index == -1) {
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                failureToThrow = AuthError.OtpExpired
                return@edit
            }
            val challenge = challenges[index]
            if (challenge.attempts >= MAX_OTP_ATTEMPTS) {
                challenges.removeAt(index)
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                failureToThrow = AuthError.OtpTooManyAttempts
                return@edit
            }
            if (!PasswordHasher.verify(cleanedOtp, challenge.secretHash)) {
                val updatedAttempts = challenge.attempts + 1
                if (updatedAttempts >= MAX_OTP_ATTEMPTS) {
                    challenges.removeAt(index)
                    failureToThrow = AuthError.OtpTooManyAttempts
                } else {
                    challenges[index] = challenge.copy(attempts = updatedAttempts)
                    failureToThrow = AuthError.InvalidOtp
                }
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                return@edit
            }

            challenges.removeAt(index)
            challenges.removeAll { it.accountId == challenge.accountId && it.kind == RESET_KIND_TOKEN }
            challenges.add(
                StoredResetChallenge(
                    id = UUID.randomUUID().toString(),
                    accountId = challenge.accountId,
                    kind = RESET_KIND_TOKEN,
                    channel = channel,
                    destination = challenge.destination,
                    secretHash = resetTokenHash,
                    expiresAtMillis = now + RESET_CHALLENGE_TTL_MILLIS,
                    attempts = 0
                )
            )
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        failureToThrow?.let { throw AuthException(it) }
        resetToken
    }

    override suspend fun requestPasswordResetLink(email: String): PasswordResetChallenge =
        withContext(Dispatchers.IO) {
            val normalizedEmail = normalizeResetDestination(PasswordResetChannel.EMAIL, email)
            val token = generateResetToken()
            val tokenHash = PasswordHasher.hash(token)
            val expiresAt = System.currentTimeMillis() + RESET_CHALLENGE_TTL_MILLIS

            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY])
                val account = records.firstOrNull {
                    matchesIdentity(it, LocalLoginIdentityType.EMAIL, normalizedEmail)
                } ?: throw AuthException(AuthError.AccountNotFound)
                val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                    .filterNot { it.accountId == account.id && it.kind == RESET_KIND_TOKEN }
                    .toMutableList()
                challenges.add(
                    StoredResetChallenge(
                        id = UUID.randomUUID().toString(),
                        accountId = account.id,
                        kind = RESET_KIND_TOKEN,
                        channel = PasswordResetChannel.EMAIL,
                        destination = normalizedEmail,
                        secretHash = tokenHash,
                        expiresAtMillis = expiresAt,
                        attempts = 0
                    )
                )
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
            }
            PasswordResetChallenge(
                channel = PasswordResetChannel.EMAIL,
                destination = normalizedEmail,
                expiresAtMillis = expiresAt,
                devResetLink = "$RESET_DEEP_LINK_PREFIX$token"
            )
        }

    override suspend fun validatePasswordResetToken(token: String): Boolean =
        withContext(Dispatchers.IO) {
            val cleanedToken = token.trim()
            if (cleanedToken.isEmpty()) return@withContext false
            val now = System.currentTimeMillis()
            val preferences = dataStore.data.first()
            parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY]).any {
                it.kind == RESET_KIND_TOKEN &&
                    it.expiresAtMillis > now &&
                    PasswordHasher.verify(cleanedToken, it.secretHash)
            }
        }

    override suspend fun resetPasswordWithToken(
        token: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        val cleanedToken = token.trim()
        if (cleanedToken.isEmpty()) {
            throw AuthException(AuthError.InvalidResetLink)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        val now = System.currentTimeMillis()

        dataStore.edit { preferences ->
            val challenges = parseResetChallenges(preferences[RESET_CHALLENGES_JSON_KEY])
                .filter { it.expiresAtMillis > now }
                .toMutableList()
            val challengeIndex = challenges.indexOfFirst {
                it.kind == RESET_KIND_TOKEN && PasswordHasher.verify(cleanedToken, it.secretHash)
            }
            if (challengeIndex == -1) {
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                throw AuthException(AuthError.InvalidResetLink)
            }
            val challenge = challenges[challengeIndex]
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val accountIndex = records.indexOfFirst { it.id == challenge.accountId }
            if (accountIndex == -1) {
                challenges.removeAt(challengeIndex)
                preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
                throw AuthException(AuthError.AccountNotFound)
            }
            records[accountIndex] = records[accountIndex].copy(passwordHash = newHash)
            challenges.removeAll { it.accountId == challenge.accountId }
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
            preferences[RESET_CHALLENGES_JSON_KEY] = serializeResetChallenges(challenges)
        }
        Unit
    }

    private fun normalizeResetDestination(
        channel: PasswordResetChannel,
        destination: String
    ): String {
        val trimmed = destination.trim()
        if (trimmed.isEmpty()) throw AuthException(AuthError.MissingRequiredFields)
        return when (channel) {
            PasswordResetChannel.EMAIL -> {
                val lower = trimmed.lowercase()
                if (!EMAIL_REGEX.matches(lower)) throw AuthException(AuthError.InvalidEmail)
                lower
            }
            PasswordResetChannel.SMS -> trimmed
        }
    }

    private fun destinationMatches(
        channel: PasswordResetChannel,
        stored: String,
        candidate: String
    ): Boolean = when (channel) {
        PasswordResetChannel.EMAIL -> stored.equals(candidate, ignoreCase = true)
        PasswordResetChannel.SMS -> CountryDialCodes.matchesMobileNumber(stored, candidate)
    }

    private fun generateOtpCode(): String {
        val value = SECURE_RANDOM.nextInt(1_000_000)
        return value.toString().padStart(6, '0')
    }

    private fun generateResetToken(): String {
        val bytes = ByteArray(24)
        SECURE_RANDOM.nextBytes(bytes)
        return bytes.joinToString(separator = "") { "%02x".format(it) }
    }

    override suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ) = withContext(Dispatchers.IO) {
        if (currentPassword.isEmpty()) {
            throw AuthException(AuthError.MissingRequiredFields)
        }
        validateNewPassword(newPassword, confirmPassword)
        val newHash = PasswordHasher.hash(newPassword)
        dataStore.edit { preferences ->
            val activeId = preferences[ACTIVE_ACCOUNT_ID_KEY]
                ?: throw AuthException(AuthError.AccountNotFound)
            val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
            val index = records.indexOfFirst { it.id == activeId }
            if (index == -1) throw AuthException(AuthError.AccountNotFound)
            val account = records[index]
            val storedHash = account.passwordHash ?: throw AuthException(AuthError.CurrentPasswordIncorrect)
            if (!PasswordHasher.verify(currentPassword, storedHash)) {
                throw AuthException(AuthError.CurrentPasswordIncorrect)
            }
            records[index] = account.copy(passwordHash = newHash)
            preferences[ACCOUNTS_JSON_KEY] = serializeRecords(records)
        }
        Unit
    }

    private fun validateNewPassword(newPassword: String, confirmPassword: String) {
        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            throw AuthException(AuthError.PasswordTooShort)
        }
        if (newPassword != confirmPassword) {
            throw AuthException(AuthError.PasswordsDoNotMatch)
        }
    }

    private fun matchesIdentity(
        record: StoredAccount,
        identityType: LocalLoginIdentityType,
        normalizedIdentity: String
    ): Boolean = when (identityType) {
        LocalLoginIdentityType.EMAIL ->
            record.email.equals(normalizedIdentity, ignoreCase = true)
        LocalLoginIdentityType.MOBILE ->
            CountryDialCodes.matchesMobileNumber(record.mobileNumber, normalizedIdentity)
        LocalLoginIdentityType.USERNAME ->
            record.username.equals(normalizedIdentity, ignoreCase = true)
    }

    override suspend fun logout() {
        dataStore.edit { preferences ->
            preferences.remove(ACTIVE_ACCOUNT_ID_KEY)
        }
    }

    private fun parseRecords(raw: String?): List<StoredAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val provider = runCatching {
                        AuthProvider.valueOf(item.optString("provider", AuthProvider.LOCAL.name))
                    }.getOrDefault(AuthProvider.LOCAL)
                    add(
                        StoredAccount(
                            id = id,
                            firstName = item.optString("firstName"),
                            lastName = item.optString("lastName"),
                            email = item.optString("email"),
                            mobileNumber = item.optString("mobileNumber"),
                            username = item.optString("username"),
                            dateOfBirth = item.optString("dateOfBirth"),
                            gender = item.optString("gender"),
                            residentialAddress = item.optString("residentialAddress"),
                            permanentAddress = item.optString("permanentAddress"),
                            provider = provider,
                            passwordHash = item.optString("passwordHash").takeIf { it.isNotBlank() },
                            pinHash = item.optString("pinHash").takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeRecords(records: List<StoredAccount>): String {
        val array = JSONArray()
        records.forEach { account ->
            array.put(
                JSONObject().apply {
                    put("id", account.id)
                    put("firstName", account.firstName)
                    put("lastName", account.lastName)
                    put("email", account.email)
                    put("mobileNumber", account.mobileNumber)
                    put("username", account.username)
                    put("dateOfBirth", account.dateOfBirth)
                    put("gender", account.gender)
                    put("residentialAddress", account.residentialAddress)
                    put("permanentAddress", account.permanentAddress)
                    put("provider", account.provider.name)
                    account.passwordHash?.let { put("passwordHash", it) }
                    account.pinHash?.let { put("pinHash", it) }
                }
            )
        }
        return array.toString()
    }

    private data class StoredAccount(
        val id: String,
        val firstName: String,
        val lastName: String,
        val email: String,
        val mobileNumber: String,
        val username: String,
        val dateOfBirth: String,
        val gender: String,
        val residentialAddress: String,
        val permanentAddress: String,
        val provider: AuthProvider,
        val passwordHash: String?,
        val pinHash: String?
    ) {
        fun toDomain(): UserAccount {
            val fullName = listOf(firstName.trim(), lastName.trim())
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .ifEmpty { email.ifEmpty { username.ifEmpty { mobileNumber } } }
            return UserAccount(
                id = id,
                firstName = firstName,
                lastName = lastName,
                fullName = fullName,
                email = email,
                mobileNumber = mobileNumber,
                username = username,
                dateOfBirth = dateOfBirth,
                gender = gender,
                residentialAddress = residentialAddress,
                permanentAddress = permanentAddress,
                provider = provider,
                hasPin = !pinHash.isNullOrBlank(),
                hasPassword = !passwordHash.isNullOrBlank()
            )
        }
    }

    private fun parseResetChallenges(raw: String?): List<StoredResetChallenge> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val accountId = item.optString("accountId").takeIf { it.isNotBlank() } ?: continue
                    val kind = item.optString("kind").takeIf { it.isNotBlank() } ?: continue
                    val channel = runCatching {
                        PasswordResetChannel.valueOf(item.optString("channel", PasswordResetChannel.EMAIL.name))
                    }.getOrDefault(PasswordResetChannel.EMAIL)
                    add(
                        StoredResetChallenge(
                            id = id,
                            accountId = accountId,
                            kind = kind,
                            channel = channel,
                            destination = item.optString("destination"),
                            secretHash = item.optString("secretHash"),
                            expiresAtMillis = item.optLong("expiresAtMillis"),
                            attempts = item.optInt("attempts", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeResetChallenges(challenges: List<StoredResetChallenge>): String {
        val array = JSONArray()
        challenges.forEach { challenge ->
            array.put(
                JSONObject().apply {
                    put("id", challenge.id)
                    put("accountId", challenge.accountId)
                    put("kind", challenge.kind)
                    put("channel", challenge.channel.name)
                    put("destination", challenge.destination)
                    put("secretHash", challenge.secretHash)
                    put("expiresAtMillis", challenge.expiresAtMillis)
                    put("attempts", challenge.attempts)
                }
            )
        }
        return array.toString()
    }

    private data class StoredResetChallenge(
        val id: String,
        val accountId: String,
        val kind: String,
        val channel: PasswordResetChannel,
        val destination: String,
        val secretHash: String,
        val expiresAtMillis: Long,
        val attempts: Int
    )

    private companion object {
        val ACCOUNTS_JSON_KEY = stringPreferencesKey("accounts_json")
        val ACTIVE_ACCOUNT_ID_KEY = stringPreferencesKey("active_account_id")
        val LAST_LOCAL_ACCOUNT_ID_KEY = stringPreferencesKey("last_local_account_id")
        val RESET_CHALLENGES_JSON_KEY = stringPreferencesKey("password_reset_challenges_json")
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val PIN_REGEX = Regex("^\\d{4,6}$")
        val OTP_REGEX = Regex("^\\d{6}$")
        val SECURE_RANDOM = SecureRandom()
        const val MIN_PASSWORD_LENGTH = 6
        const val MAX_OTP_ATTEMPTS = 5
        const val RESET_CHALLENGE_TTL_MILLIS = 10 * 60 * 1000L
        const val RESET_KIND_OTP = "otp"
        const val RESET_KIND_TOKEN = "token"
        const val RESET_DEEP_LINK_PREFIX = "finvault://reset-password?token="
    }
}

object PasswordHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 600_000
    private const val LEGACY_ITERATIONS = 120_000
    private const val MIN_ITERATIONS = 10_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun hash(secret: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = derive(secret, salt, ITERATIONS)
        return "$ITERATIONS:${salt.toHex()}:${derived.toHex()}"
    }

    fun verify(secret: String, storedHash: String?): Boolean {
        if (storedHash.isNullOrBlank()) return false
        val parts = storedHash.split(":")
        val iterations: Int
        val saltHex: String
        val hashHex: String
        when (parts.size) {
            2 -> {
                iterations = LEGACY_ITERATIONS
                saltHex = parts[0]
                hashHex = parts[1]
            }
            3 -> {
                iterations = parts[0].toIntOrNull()
                    ?.takeIf { it in MIN_ITERATIONS..MAX_ITERATIONS }
                    ?: return false
                saltHex = parts[1]
                hashHex = parts[2]
            }
            else -> return false
        }
        val salt = saltHex.fromHexOrNull() ?: return false
        val expected = hashHex.fromHexOrNull() ?: return false
        val actual = derive(secret, salt, iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String =
        joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun String.fromHexOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { index ->
                substring(index * 2, index * 2 + 2).toInt(16).toByte()
            }
        } catch (numberFormatException: NumberFormatException) {
            AppLog.e("PASSWORD HASHER", "fromHexOrNull :: Invalid hex input", numberFormatException)
            null
        }
    }
}
