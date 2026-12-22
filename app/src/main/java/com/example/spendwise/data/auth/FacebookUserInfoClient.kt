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

data class FacebookProfile(
    val id: String,
    val email: String?,
    val name: String?
)

@Singleton
class FacebookUserInfoClient @Inject constructor() {
    suspend fun fetchProfile(accessToken: String): FacebookProfile = withContext(Dispatchers.IO) {
        val connection = try {
            (URL(GRAPH_ME_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
        } catch (exception: IOException) {
            AppLog.e(TAG, "fetchProfile :: Unable to connect to Facebook Graph endpoint", exception)
            throw AuthException(AuthError.FacebookSignInFailed, cause = exception)
        }

        try {
            if (connection.responseCode !in 200..299) {
                AppLog.e(TAG, "fetchProfile :: Facebook Graph request failed with status=${connection.responseCode}")
                throw AuthException(AuthError.FacebookSignInFailed)
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val id = json.optString("id").trim()
            if (id.isEmpty()) {
                throw AuthException(AuthError.FacebookSignInFailed)
            }
            val email = json.optString("email").trim().takeIf { it.isNotEmpty() }
            val name = json.optString("name").trim().takeIf { it.isNotEmpty() }
            FacebookProfile(id = id, email = email, name = name)
        } catch (exception: AuthException) {
            throw exception
        } catch (exception: Exception) {
            AppLog.e(TAG, "fetchProfile :: Failed to read Facebook profile", exception)
            throw AuthException(AuthError.FacebookSignInFailed, cause = exception)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val TAG = "FACEBOOK USER INFO"
        const val GRAPH_ME_URL = "https://graph.facebook.com/me?fields=id,name,email"
        const val TIMEOUT_MS = 15_000
    }
}
