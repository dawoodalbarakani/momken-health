package com.momken.health.auth

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EncryptedHealthBackupTest {
    private val snapshot = LocalHealthSnapshot(
        profile = PatientProfile(userId = "local-device", fullName = "Backup User"),
        attachments = listOf(LocalHealthAttachment("123e4567-e89b-12d3-a456-426614174000", "scan.pdf", "application/pdf", 4, "2026-12-05T10:00:00Z"))
    )
    private val attachments = mapOf("123e4567-e89b-12d3-a456-426614174000" to byteArrayOf(1, 2, 3, 4))
    private val passphrase = "correct horse battery staple"

    @Test fun roundTripsSnapshotAndAttachmentBytes() {
        val envelope = EncryptedHealthBackup.create(snapshot, attachments, passphrase)
        val restored = EncryptedHealthBackup.open(envelope, passphrase)
        assertEquals(snapshot, restored.snapshot)
        assertArrayEquals(attachments.values.single(), restored.attachments.values.single())
    }

    @Test fun rejectsWrongPassphrase() {
        val envelope = EncryptedHealthBackup.create(snapshot, attachments, passphrase)
        assertThrows(Exception::class.java) { EncryptedHealthBackup.open(envelope, "another sufficiently long passphrase") }
    }

    @Test fun rejectsTamperedEnvelope() {
        val envelope = EncryptedHealthBackup.create(snapshot, attachments, passphrase)
        val tampered = envelope.dropLast(3) + "abc"
        assertThrows(Exception::class.java) { EncryptedHealthBackup.open(tampered, passphrase) }
    }

    @Test fun rejectsUnsupportedVersion() {
        val envelope = EncryptedHealthBackup.create(snapshot, attachments, passphrase)
        val unsupported = org.json.JSONObject(envelope).put("version", 99).toString()
        assertThrows(IllegalArgumentException::class.java) { EncryptedHealthBackup.open(unsupported, passphrase) }
    }

    @Test fun rejectsEmptyPassphrase() {
        assertThrows(IllegalArgumentException::class.java) { EncryptedHealthBackup.create(snapshot, attachments, "") }
        assertThrows(IllegalArgumentException::class.java) { EncryptedHealthBackup.open("{}", "") }
    }

    @Test fun rejectsAttachmentWhosePayloadDigestDoesNotMatch() {
        val envelope = org.json.JSONObject(EncryptedHealthBackup.create(snapshot, attachments, passphrase))
        val salt = java.util.Base64.getDecoder().decode(envelope.getString("salt"))
        val originalNonce = java.util.Base64.getDecoder().decode(envelope.getString("nonce"))
        val originalCiphertext = java.util.Base64.getDecoder().decode(envelope.getString("ciphertext"))
        val keySpec = javax.crypto.spec.PBEKeySpec(passphrase.toCharArray(), salt, 210_000, 256)
        val key = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(keySpec).encoded
        keySpec.clearPassword()
        val aad = "MomkenHealthBackup|1|PBKDF2-HMAC-SHA256".toByteArray()
        val decryptor = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        decryptor.init(javax.crypto.Cipher.DECRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"), javax.crypto.spec.GCMParameterSpec(128, originalNonce))
        decryptor.updateAAD(aad)
        val payload = org.json.JSONObject(String(decryptor.doFinal(originalCiphertext), Charsets.UTF_8))
        payload.getJSONArray("attachments").getJSONObject(0)
            .put("data", java.util.Base64.getEncoder().encodeToString(byteArrayOf(9, 9, 9, 9)))
        val encryptor = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        encryptor.init(javax.crypto.Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(key, "AES"))
        encryptor.updateAAD(aad)
        val alteredCiphertext = encryptor.doFinal(payload.toString().toByteArray(Charsets.UTF_8))
        envelope.put("nonce", java.util.Base64.getEncoder().encodeToString(encryptor.iv))
            .put("ciphertext", java.util.Base64.getEncoder().encodeToString(alteredCiphertext))
        assertThrows(IllegalArgumentException::class.java) { EncryptedHealthBackup.open(envelope.toString(), passphrase) }
    }

    @Test fun rejectsAttachmentWithoutMatchingSnapshotMetadata() {
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedHealthBackup.create(snapshot, mapOf("not-a-uuid" to byteArrayOf(9)), passphrase)
        }
    }
}
