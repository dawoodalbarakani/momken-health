package com.momken.health.auth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import javax.crypto.KeyGenerator

class LocalAttachmentCryptoTest {
    private fun key() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test fun encryptsWithFreshNonceAndDecryptsExactly() {
        val key = key()
        val plaintext = "private medical report".toByteArray()
        val first = LocalAttachmentCrypto.encrypt(plaintext, key)
        val second = LocalAttachmentCrypto.encrypt(plaintext, key)
        assertFalse(first.contentEquals(plaintext))
        assertFalse(first.contentEquals(second))
        assertArrayEquals(plaintext, LocalAttachmentCrypto.decrypt(first, key))
    }

    @Test fun rejectsModifiedCiphertext() {
        val key = key()
        val encrypted = LocalAttachmentCrypto.encrypt("report".toByteArray(), key)
        val tampered = encrypted.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertThrows(Exception::class.java) { LocalAttachmentCrypto.decrypt(tampered, key) }
    }

    @Test fun rejectsTruncatedPayload() {
        assertThrows(IllegalArgumentException::class.java) { LocalAttachmentCrypto.decrypt(ByteArray(8), key()) }
    }
}
