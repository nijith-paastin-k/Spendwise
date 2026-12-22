package com.example.spendwise.domain.preferences

import kotlinx.coroutines.flow.Flow

enum class AppLockTimeout(val seconds: Int) {
    IMMEDIATE(0),
    ONE_MINUTE(60),
    FIVE_MINUTES(300);

    companion object {
        fun fromSeconds(seconds: Int): AppLockTimeout =
            entries.firstOrNull { it.seconds == seconds } ?: IMMEDIATE
    }
}

data class AppLockPreferences(
    val isEnabled: Boolean = false,
    val pinHash: String? = null,
    val useBiometric: Boolean = true,
    val autoLockTimeoutSeconds: Int = 0,
) {
    val isActive: Boolean
        get() = isEnabled && !pinHash.isNullOrBlank()

    val timeout: AppLockTimeout
        get() = AppLockTimeout.fromSeconds(autoLockTimeoutSeconds)

    fun shouldLockAfterBackground(
        backgroundedAtMillis: Long?,
        nowMillis: Long,
    ): Boolean {
        if (!isActive || backgroundedAtMillis == null) return false
        val elapsedMillis = (nowMillis - backgroundedAtMillis).coerceAtLeast(0L)
        return elapsedMillis >= autoLockTimeoutSeconds.coerceAtLeast(0) * 1000L
    }

    companion object {
        val DEFAULT = AppLockPreferences()
        const val LOCKOUT_MAX_ATTEMPTS = 5
        const val LOCKOUT_DURATION_SECONDS = 30
        private val PIN_REGEX = Regex("""^\d{4,6}$""")

        fun isValidPin(pin: String): Boolean = PIN_REGEX.matches(pin.trim())

        fun remainingLockoutSeconds(lockedUntilMillis: Long, nowMillis: Long): Int {
            val remainingMillis = lockedUntilMillis - nowMillis
            if (remainingMillis <= 0L) return 0
            return ((remainingMillis + 999L) / 1000L).toInt()
        }
    }
}

interface AppLockPreferenceRepository {
    val appLockPreferences: Flow<AppLockPreferences>
    suspend fun setAppLockPreferences(preferences: AppLockPreferences)
}
