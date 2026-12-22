package com.example.spendwise.domain.auth

import java.util.Locale

object AccountScopeKey {
    private val INVALID_KEY_CHARS = Regex("""[^a-zA-Z0-9_-]""")

    fun sanitize(accountId: String?): String? {
        val trimmed = accountId?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val cleaned = INVALID_KEY_CHARS.replace(trimmed, "_")
            .trim('_')
            .lowercase(Locale.ROOT)
        return cleaned.takeIf { it.isNotEmpty() }
    }

    fun scopedPreferenceKey(baseKey: String, accountId: String?): String {
        val safe = sanitize(accountId) ?: return baseKey
        return "${baseKey}_$safe"
    }

    fun scopedFileName(prefix: String, extension: String, accountId: String?): String {
        val safe = sanitize(accountId) ?: return "$prefix.$extension"
        return "${prefix}_$safe.$extension"
    }

    fun shouldReadLegacyValue(legacyOwner: String?, accountId: String?): Boolean {
        val current = sanitize(accountId) ?: return false
        val owner = sanitize(legacyOwner) ?: return true
        return owner == current
    }
}
