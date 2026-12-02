package com.example

import com.example.core.SecurityCrypto
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SecurityBackupRobolectricTest {

    @Test
    fun `pin hashing verifies correct pin and rejects wrong pin`() {
        val salt = SecurityCrypto.generateSaltBase64()
        val hash = SecurityCrypto.hashPin("4829", salt)
        assertTrue(SecurityCrypto.verifyPin("4829", salt, hash))
        assertFalse(SecurityCrypto.verifyPin("1234", salt, hash))
    }

    @Test
    fun `aes gcm backup encryption round trips and rejects wrong passphrase`() {
        val sampleJson = """{"schemaVersion":1,"wallets":[{"id":"w1","name":"Cash"}]}"""
        val encrypted = SecurityCrypto.encryptBackup(sampleJson, "StrongPass#2026")
        val decrypted = SecurityCrypto.decryptBackup(encrypted, "StrongPass#2026")
        assertEquals(sampleJson, decrypted)

        var failed = false
        try {
            SecurityCrypto.decryptBackup(encrypted, "WrongPass")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue(failed)
    }
}
