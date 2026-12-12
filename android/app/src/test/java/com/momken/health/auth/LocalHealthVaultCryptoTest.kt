package com.momken.health.auth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.KeyGenerator

class LocalHealthVaultCryptoTest {
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun encryptsAndDecryptsVaultSnapshotBytes() {
        val key = key()
        val plaintext = """{"profile":{"full_name":"Local patient"}}""".toByteArray()
        val encrypted = LocalHealthVaultCrypto.encrypt(plaintext, key)
        assertFalse(encrypted.contentEquals(plaintext))
        assertArrayEquals(plaintext, LocalHealthVaultCrypto.decrypt(encrypted, key))
    }

    @Test fun vaultEncryptionUsesFreshNonce() {
        val key = key()
        val plaintext = "same snapshot".toByteArray()
        assertFalse(LocalHealthVaultCrypto.encrypt(plaintext, key).contentEquals(LocalHealthVaultCrypto.encrypt(plaintext, key)))
    }

    @Test fun rejectsTamperedVaultCiphertext() {
        val key = key()
        val encrypted = LocalHealthVaultCrypto.encrypt("patient data".toByteArray(), key)
        val tampered = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertThrows(Exception::class.java) { LocalHealthVaultCrypto.decrypt(tampered, key) }
    }
}
