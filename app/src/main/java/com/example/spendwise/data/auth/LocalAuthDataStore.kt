package com.example.spendwise.data.auth

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.AuthException
import com.example.spendwise.domain.auth.AuthProvider
import com.example.spendwise.domain.auth.AuthRepository
import com.example.spendwise.domain.auth.LocalLoginCredentialType
import com.example.spendwise.domain.auth.LocalLoginIdentityType
import com.example.spendwise.domain.auth.RegistrationRequest
import com.example.spendwise.domain.auth.UserAccount
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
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
            val mobileDigits = mobile.filter(Char::isDigit)

            var created: StoredAccount? = null
            dataStore.edit { preferences ->
                val records = parseRecords(preferences[ACCOUNTS_JSON_KEY]).toMutableList()
                val duplicate = records.any { existing ->
                    (email.isNotEmpty() && existing.email.equals(email, ignoreCase = true)) ||
                        (mobileDigits.isNotEmpty() && existing.mobileNumber.filter(Char::isDigit) == mobileDigits) ||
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
                preferences[ACTIVE_ACCOUNT_ID_KEY] = account.id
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
                    LocalLoginIdentityType.MOBILE -> {
                        val inputDigits = normalizedIdentity.filter(Char::isDigit)
                        inputDigits.isNotEmpty() &&
                            record.mobileNumber.filter(Char::isDigit) == inputDigits
                    }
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

    private companion object {
        val ACCOUNTS_JSON_KEY = stringPreferencesKey("accounts_json")
        val ACTIVE_ACCOUNT_ID_KEY = stringPreferencesKey("active_account_id")
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val PIN_REGEX = Regex("^\\d{4,6}$")
        const val MIN_PASSWORD_LENGTH = 6
    }
}
