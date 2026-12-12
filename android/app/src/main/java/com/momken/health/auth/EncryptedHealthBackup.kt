package com.momken.health.auth

import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class RestoredHealthBackup(val snapshot: LocalHealthSnapshot, val attachments: Map<String, ByteArray>)

/** Portable passphrase-encrypted backup; independent of this device Android Keystore. */
object EncryptedHealthBackup {
    private const val FORMAT = "momken-health-backup"
    private const val VERSION = 1
    private const val KDF = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val KEY_BITS = 256
    private const val TAG_BITS = 128
    private const val MIN_PASSPHRASE_LENGTH = 12
    private const val MAX_ATTACHMENT_BYTES = 20 * 1024 * 1024
    private const val AAD = "MomkenHealthBackup|1|PBKDF2-HMAC-SHA256"

    fun create(snapshot: LocalHealthSnapshot, attachmentBytes: Map<String, ByteArray>, passphrase: String): String {
        validatePassphrase(passphrase)
        val metadata = snapshot.attachments.associateBy { it.id }
        require(metadata.keys == attachmentBytes.keys) { "Backup must include the exact set of attachment files referenced by the health record" }
        attachmentBytes.forEach { (id, bytes) ->
            require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid attachment identifier" }
            require(bytes.isNotEmpty() && bytes.size <= MAX_ATTACHMENT_BYTES) { "Attachment size is invalid" }
            require(metadata.getValue(id).sizeBytes == bytes.size.toLong()) { "Attachment size does not match its metadata" }
        }
        val attachmentArray = JSONArray()
        attachmentBytes.toSortedMap().forEach { (id, bytes) ->
            attachmentArray.put(JSONObject().put("id", id).put("sha256", sha256(bytes))
                .put("data", Base64.getEncoder().encodeToString(bytes)))
        }
        val payload = JSONObject().put("snapshot", LocalHealthVaultCodec.encode(snapshot))
            .put("attachments", attachmentArray).toString().toByteArray(StandardCharsets.UTF_8)
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt))
        cipher.updateAAD(AAD.toByteArray(StandardCharsets.UTF_8))
        val encrypted = cipher.doFinal(payload)
        val nonce = cipher.iv
        require(nonce.size == NONCE_BYTES) { "Unexpected AES-GCM nonce size" }
        return JSONObject().put("format", FORMAT).put("version", VERSION).put("kdf", KDF)
            .put("iterations", ITERATIONS).put("cipher", "AES-256-GCM")
            .put("salt", Base64.getEncoder().encodeToString(salt))
            .put("nonce", Base64.getEncoder().encodeToString(nonce))
            .put("ciphertext", Base64.getEncoder().encodeToString(encrypted)).toString()
    }

    fun open(envelopeJson: String, passphrase: String): RestoredHealthBackup {
        validatePassphrase(passphrase)
        val envelope = JSONObject(envelopeJson)
        require(envelope.optString("format") == FORMAT) { "Unsupported backup format" }
        require(envelope.optInt("version", -1) == VERSION) { "Unsupported backup version" }
        require(envelope.optString("kdf") == KDF && envelope.optInt("iterations", -1) == ITERATIONS) { "Unsupported backup key derivation settings" }
        require(envelope.optString("cipher") == "AES-256-GCM") { "Unsupported backup encryption" }
        val salt = Base64.getDecoder().decode(envelope.getString("salt"))
        val nonce = Base64.getDecoder().decode(envelope.getString("nonce"))
        val ciphertext = Base64.getDecoder().decode(envelope.getString("ciphertext"))
        require(salt.size == SALT_BYTES && nonce.size == NONCE_BYTES && ciphertext.size > 16) { "Backup envelope is incomplete" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(AAD.toByteArray(StandardCharsets.UTF_8))
        val payload = JSONObject(String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8))
        val snapshot = LocalHealthVaultCodec.decode(payload.getString("snapshot"))
        val expected = snapshot.attachments.associateBy { it.id }
        val entries = payload.getJSONArray("attachments")
        val restored = LinkedHashMap<String, ByteArray>()
        for (index in 0 until entries.length()) {
            val item = entries.getJSONObject(index)
            val id = item.getString("id")
            require(id in expected && id !in restored) { "Backup contains an unknown or duplicate attachment" }
            val bytes = Base64.getDecoder().decode(item.getString("data"))
            require(bytes.isNotEmpty() && bytes.size <= MAX_ATTACHMENT_BYTES) { "Backup attachment size is invalid" }
            require(expected.getValue(id).sizeBytes == bytes.size.toLong()) { "Backup attachment size does not match metadata" }
            require(MessageDigest.isEqual(sha256(bytes).toByteArray(StandardCharsets.US_ASCII), item.getString("sha256").toByteArray(StandardCharsets.US_ASCII))) {
                "Backup attachment integrity check failed"
            }
            restored[id] = bytes
        }
        require(restored.keys == expected.keys) { "Backup is missing one or more attachment files" }
        return RestoredHealthBackup(snapshot, restored)
    }

    private fun validatePassphrase(passphrase: String) {
        require(passphrase.length >= MIN_PASSPHRASE_LENGTH) { "Use a backup passphrase with at least $MIN_PASSPHRASE_LENGTH characters" }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
