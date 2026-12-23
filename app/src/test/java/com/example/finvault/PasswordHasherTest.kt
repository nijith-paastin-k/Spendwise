package com.example.finvault

import com.example.finvault.presentation.utils.PasswordHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {
    @Test
    fun hashesWithRandomSaltAndVerifiesCorrectSecret() {
        val hash1 = PasswordHasher.hash("secret123")
        val hash2 = PasswordHasher.hash("secret123")

        assertNotEquals(hash1, hash2)
        assertTrue(PasswordHasher.verify("secret123", hash1))
        assertTrue(PasswordHasher.verify("secret123", hash2))
        assertFalse(PasswordHasher.verify("wrong123", hash1))
        assertFalse(PasswordHasher.verify("secret123", "malformed"))
        assertFalse(PasswordHasher.verify("secret123", null))
    }
}
