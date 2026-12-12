package com.momken.health.auth

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

data class LocalHealthBackupSummary(
    val medicalRecordCount: Int,
    val attachmentCount: Int,
    val careCollectionCount: Int,
    val journalEntryCount: Int
)

/** Coordinates encrypted file export, scoped sync payloads, and validated local restore. */
class LocalHealthBackupManager(
    private val healthVault: AndroidLocalHealthVault,
    private val attachmentVault: LocalAttachmentVault
) {
    fun createEncryptedBackup(passphrase: String): Pair<String, LocalHealthBackupSummary> {
        val snapshot = healthVault.read()
        val attachmentBytes = attachmentVault.exportAllForEncryptedBackup()
        val envelope = EncryptedHealthBackup.create(snapshot, attachmentBytes, passphrase)
        return envelope to snapshot.summary()
    }

    fun previewScope(scope: String): LocalHealthScopePreview =
        LocalHealthScopeProjection.preview(healthVault.read(), scope)

    /** Creates a scope-isolated portable encrypted payload; the caller must ask the user first. */
    fun createScopedEncryptedPayload(scope: String, passphrase: String): Pair<String, LocalHealthScopePreview> {
        val snapshot = healthVault.read()
        val projected = LocalHealthScopeProjection.project(snapshot, scope)
        val attachmentBytes = if (scope == "medical_records") attachmentVault.exportAllForEncryptedBackup() else emptyMap()
        val envelope = EncryptedHealthBackup.create(projected, attachmentBytes, passphrase)
        return envelope to LocalHealthScopeProjection.preview(snapshot, scope)
    }

    /** Persists ciphertext only; passphrases and projected plaintext are never placed in the outbox. */
    fun stageSyncOutbox(scope: String, passphrase: String, purpose: String, expectedRevision: Long): LocalSyncOutboxEntry {
        require(expectedRevision >= 0) { "Invalid remote revision" }
        require(purpose.isNotBlank() && purpose.length <= 200) { "A sync purpose is required" }
        val (envelope, _) = createScopedEncryptedPayload(scope, passphrase)
        val payloadBytes = envelope.toByteArray(StandardCharsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(payloadBytes)
            .joinToString("") { "%02x".format(it) }
        val entry = LocalSyncOutboxEntry(
            idempotencyKey = UUID.randomUUID().toString(),
            scope = scope,
            expectedRevision = expectedRevision,
            encryptedPayload = envelope,
            sha256 = digest,
            purpose = purpose.trim(),
            policyVersion = CloudSyncConsentPolicy.CURRENT_POLICY_VERSION,
            createdAt = Instant.now().toString()
        )
        healthVault.update { current ->
            check(current.syncOutbox.none { it.scope == scope }) {
                "A pending upload already exists for this scope; retry or discard it before preparing another"
            }
            current.copy(syncOutbox = current.syncOutbox + entry)
        }
        return entry
    }

    fun pendingSyncOutbox(): List<LocalSyncOutboxEntry> = healthVault.read().syncOutbox

    fun removeSyncOutbox(idempotencyKey: String) {
        healthVault.update { current ->
            current.copy(syncOutbox = current.syncOutbox.filterNot { it.idempotencyKey == idempotencyKey })
        }
    }

    fun removeSyncOutboxForScope(scope: String) {
        healthVault.update { current ->
            current.copy(syncOutbox = current.syncOutbox.filterNot { it.scope == scope })
        }
    }

    fun restoreEncryptedBackup(envelope: String, passphrase: String): LocalHealthBackupSummary {
        // Decrypt and validate every byte before changing either active local store.
        val restored = EncryptedHealthBackup.open(envelope, passphrase)
        attachmentVault.replaceAllFromValidatedBackup(restored.snapshot, restored.attachments)
        return restored.snapshot.summary()
    }

    private fun LocalHealthSnapshot.summary() = LocalHealthBackupSummary(
        medicalRecordCount = records.size,
        attachmentCount = attachments.size,
        careCollectionCount = careItems.values.sumOf { it.size },
        journalEntryCount = journalEntries.size
    )
}
