package com.example.spendwise.data.auth

import com.example.spendwise.core.logging.AppLog
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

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
