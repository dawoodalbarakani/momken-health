package com.momken.health.auth

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.AtomicFile
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.time.Instant
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM envelope helper kept separate so its integrity properties are unit-testable. */
object LocalAttachmentCrypto {
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128
    fun encrypt(plaintext: ByteArray, key: SecretKey): ByteArray {
        require(plaintext.isNotEmpty()) { "Document is empty" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(plaintext)
    }
    fun decrypt(payload: ByteArray, key: SecretKey): ByteArray {
        require(payload.size > IV_BYTES) { "Encrypted attachment is invalid" }
        val iv = payload.copyOfRange(0, IV_BYTES)
        val ciphertext = payload.copyOfRange(IV_BYTES, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}

/**
 * Stores imported health documents encrypted with a device-bound Android Keystore key.
 * Ciphertext lives under noBackupFilesDir and is never copied into Android cloud backup.
 */
class LocalAttachmentVault(
    private val context: Context,
    private val healthVault: AndroidLocalHealthVault
) {
    private val parentDirectory = context.noBackupFilesDir
    private val directory = File(parentDirectory, "health-attachments").apply { mkdirs() }

    init {
        recoverPendingRestore()
    }

    fun list(): List<LocalHealthAttachment> = healthVault.read().attachments

    fun importDocument(uri: Uri, linkedRecordId: String? = null): LocalHealthAttachment {
        val resolver = context.contentResolver
        val displayName = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        } ?: "document"
        val safeName = displayName.substringAfterLast('/').substringAfterLast('\\').take(120).ifBlank { "document" }
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val input = resolver.openInputStream(uri) ?: error("Unable to open selected document")
        val bytes = input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_DOCUMENT_BYTES) { "Document exceeds the 20 MB local limit" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        require(bytes.isNotEmpty()) { "Selected document is empty" }

        val id = UUID.randomUUID().toString()
        val encrypted = LocalAttachmentCrypto.encrypt(bytes, key())
        val atomic = AtomicFile(fileFor(id))
        var stream: java.io.FileOutputStream? = null
        try {
            stream = atomic.startWrite()
            stream.write(encrypted)
            atomic.finishWrite(stream)
            stream = null
        } catch (error: Throwable) {
            stream?.let(atomic::failWrite)
            throw error
        }

        val metadata = LocalHealthAttachment(id, safeName, mimeType, bytes.size.toLong(), Instant.now().toString(), linkedRecordId)
        try {
            healthVault.update { snapshot ->
                require(snapshot.attachments.none { it.id == id })
                snapshot.copy(attachments = snapshot.attachments + metadata)
            }
        } catch (error: Throwable) {
            atomic.delete()
            throw error
        }
        return metadata
    }

    fun readDocument(id: String): ByteArray {
        val metadata = healthVault.read().attachments.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Local attachment not found")
        val payload = AtomicFile(fileFor(metadata.id)).openRead().use { it.readBytes() }
        return LocalAttachmentCrypto.decrypt(payload, key())
    }

    /** Returns plaintext only to the in-process backup flow; callers must not persist or transmit it. */
    fun exportAllForEncryptedBackup(): Map<String, ByteArray> =
        healthVault.read().attachments.associate { it.id to readDocument(it.id) }

    /**
     * Replaces attachment files and the vault snapshot as one guarded restore operation.
     * All incoming data is validated and staged before the active directory is swapped.
     * If the snapshot commit fails, the previous attachment directory is restored.
     */
    @Synchronized
    fun replaceAllFromValidatedBackup(snapshot: LocalHealthSnapshot, attachmentBytes: Map<String, ByteArray>) {
        val expected = snapshot.attachments.associateBy { it.id }
        require(expected.keys == attachmentBytes.keys) { "Backup attachment set does not match its metadata" }
        attachmentBytes.forEach { (id, bytes) ->
            require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid attachment identifier" }
            require(bytes.isNotEmpty() && bytes.size <= MAX_DOCUMENT_BYTES) { "Backup attachment size is invalid" }
            require(expected.getValue(id).sizeBytes == bytes.size.toLong()) { "Backup attachment size does not match metadata" }
        }

        check(BackupRestoreJournal.read(parentDirectory) == null) {
            "A previous restore needs recovery before another restore can start"
        }
        val stage = File(parentDirectory, "health-attachments-stage-${UUID.randomUUID()}")
        val rollback = File(parentDirectory, "health-attachments-rollback-${UUID.randomUUID()}")
        check(stage.mkdirs()) { "Unable to prepare encrypted attachment restore" }
        try {
            attachmentBytes.forEach { (id, bytes) ->
                val encrypted = LocalAttachmentCrypto.encrypt(bytes, key())
                val target = File(stage, "$id.enc")
                java.io.FileOutputStream(target).use { output ->
                    output.write(encrypted)
                    output.fd.sync()
                }
            }
            BackupRestoreJournal.write(
                parentDirectory,
                BackupRestoreJournalEntry(
                    stageDirectory = stage.name,
                    rollbackDirectory = rollback.name,
                    targetSnapshotHash = BackupRestoreJournal.snapshotHash(snapshot)
                )
            )
            check(directory.renameTo(rollback)) { "Unable to preserve current local attachments" }
            check(stage.renameTo(directory)) { "Unable to activate restored attachments" }
            healthVault.write(snapshot)
            recoverPendingRestore()
        } catch (error: Throwable) {
            runCatching { recoverPendingRestore() }.onFailure(error::addSuppressed)
            throw error
        } finally {
            if (BackupRestoreJournal.read(parentDirectory) == null) {
                stage.deleteRecursively()
            }
        }
    }

    /**
     * Reconciles the journal after process death. The vault snapshot hash is the commit marker:
     * if it matches the target, keep the new directory; otherwise restore the rollback directory.
     * Ambiguous or unreadable states preserve the journal and all recoverable files.
     */
    @Synchronized
    fun recoverPendingRestore() {
        val entry = BackupRestoreJournal.read(parentDirectory) ?: return
        val stage = File(parentDirectory, entry.stageDirectory)
        val rollback = File(parentDirectory, entry.rollbackDirectory)
        val activeSnapshot = runCatching { healthVault.read() }.getOrNull()
        val activeHash = activeSnapshot?.let(BackupRestoreJournal::snapshotHash)
        val decision = BackupRestoreRecoveryPolicy.decide(
            activeSnapshotHash = activeHash,
            targetSnapshotHash = entry.targetSnapshotHash,
            rollbackExists = rollback.exists()
        )

        when (decision) {
            BackupRestoreRecoveryDecision.KEEP_NEW -> {
                check(directory.isDirectory) { "Restored attachment directory is missing; recovery journal preserved" }
                verifyAttachmentFiles(activeSnapshot!!)
            }
            BackupRestoreRecoveryDecision.RESTORE_OLD -> {
                check(rollback.isDirectory) { "Previous attachment directory is missing; recovery journal preserved" }
                check(directory.deleteRecursively() || !directory.exists()) { "Unable to clear incomplete restored attachments" }
                check(rollback.renameTo(directory)) { "Unable to roll back local attachments; recovery journal preserved" }
                verifyAttachmentFiles(activeSnapshot!!)
            }
            BackupRestoreRecoveryDecision.KEEP_OLD -> {
                check(directory.isDirectory) { "Original attachment directory is missing; recovery journal preserved" }
                verifyAttachmentFiles(activeSnapshot!!)
            }
            BackupRestoreRecoveryDecision.BLOCK_AND_PRESERVE_JOURNAL ->
                error("Local restore state is ambiguous or the health vault cannot be read; recovery data was preserved")
        }

        check(stage.deleteRecursively() || !stage.exists()) { "Unable to clean restore staging files; recovery journal preserved" }
        check(rollback.deleteRecursively() || !rollback.exists()) { "Unable to clean rollback files; recovery journal preserved" }
        BackupRestoreJournal.delete(parentDirectory)
    }
    
    private fun verifyAttachmentFiles(snapshot: LocalHealthSnapshot) {
        snapshot.attachments.forEach { item ->
            check(fileFor(item.id).isFile) { "A required local attachment is missing; recovery journal preserved" }
        }
    }

    fun deleteDocument(id: String) {
        val exists = healthVault.read().attachments.any { it.id == id }
        if (!exists) return
        healthVault.update { snapshot -> snapshot.copy(attachments = snapshot.attachments.filterNot { it.id == id }) }
        AtomicFile(fileFor(id)).delete()
    }

    private fun fileFor(id: String): File {
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid attachment identifier" }
        return File(directory, "$id.enc")
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "momken_health_attachments_v1"
        private const val MAX_DOCUMENT_BYTES = 20 * 1024 * 1024
    }
}

object LocalAttachmentVaultRegistry {
    @Volatile var current: LocalAttachmentVault? = null
}
