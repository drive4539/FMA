package com.example

import com.example.core.SecurityCrypto
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 31, 36])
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

    @Test
    fun `moshi codegen serializes and deserializes full backup payload`() {
        val moshi = com.squareup.moshi.Moshi.Builder().build()
        val adapter = moshi.adapter(com.example.data.backup.FullBackupPayload::class.java)
        val payload = com.example.data.backup.FullBackupPayload(
            schemaVersion = 1,
            wallets = listOf(
                com.example.data.local.WalletEntity(
                    id = "w1",
                    name = "Cash",
                    type = com.example.data.local.WalletType.CASH,
                    openingBalancePoisha = 250000L
                )
            )
        )
        val json = adapter.toJson(payload)
        val restored = adapter.fromJson(json)
        assertNotNull(restored)
        assertEquals(1, restored!!.wallets.size)
        assertEquals("Cash", restored.wallets.first().name)
        assertEquals(250000L, restored.wallets.first().openingBalancePoisha)
    }
}
