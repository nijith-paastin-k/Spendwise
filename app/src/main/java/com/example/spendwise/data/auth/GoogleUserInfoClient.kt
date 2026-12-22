package com.example.spendwise.data.auth

import com.example.spendwise.core.logging.AppLog
import com.example.spendwise.domain.auth.AuthError
import com.example.spendwise.domain.auth.AuthException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class GoogleProfile(
    val email: String,
    val name: String?
)

@Singleton
class GoogleUserInfoClient @Inject constructor() {
    suspend fun fetchProfile(accessToken: String): GoogleProfile = withContext(Dispatchers.IO) {
        val connection = try {
            (URL(USER_INFO_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
        } catch (exception: IOException) {
            AppLog.e(TAG, "fetchProfile :: Unable to connect to Google userinfo endpoint", exception)
            throw AuthException(AuthError.GoogleSignInFailed)
        }

        try {
            if (connection.responseCode !in 200..299) {
                AppLog.e(TAG, "fetchProfile :: Google userinfo request failed with status=${connection.responseCode}")
                throw AuthException(AuthError.GoogleSignInFailed)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val email = json.optString("email").trim()
            if (email.isEmpty()) {
                throw AuthException(AuthError.GoogleSignInFailed)
            }
            val name = json.optString("name").trim().takeIf { it.isNotEmpty() }
            GoogleProfile(email = email, name = name)
        } catch (exception: AuthException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "fetchProfile :: Failed to read Google profile", exception)
            throw AuthException(AuthError.GoogleSignInFailed)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "GOOGLE USER INFO"
        const val USER_INFO_URL = "https://www.googleapis.com/oauth2/v3/userinfo"
        const val TIMEOUT_MS = 15_000
    }
}
