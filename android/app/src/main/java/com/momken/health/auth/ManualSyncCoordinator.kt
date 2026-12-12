package com.momken.health.auth

data class PreparedSyncScope(
    val scope: String,
    val preview: LocalHealthScopePreview,
    val currentRemoteRevision: Long,
    val replacesExistingCopy: Boolean
)

data class ManualSyncPreparation(
    val recipientUserId: String,
    val purpose: String,
    val policyVersion: Int,
    val scopes: List<PreparedSyncScope>
)

data class ManualSyncResult(
    val recipientUserId: String,
    val uploaded: List<CloudSyncReceipt>
)

/**
 * Orchestrates only explicitly invoked sync actions. Preparing stores encrypted outbox entries;
 * upload occurs only after the caller separately confirms the preview and any remote replacement.
 */
class ManualSyncCoordinator(
    private val backupManager: LocalHealthBackupManager,
    private val consentStore: AndroidCloudSyncConsentStore,
    private val remote: ManualSyncRemote
) {
    suspend fun prepare(
        token: String,
        recipientUserId: String,
        scopes: Set<String>,
        purpose: String,
        passphrase: String
    ): ManualSyncPreparation {
        require(token.isNotBlank()) { "Link your account before preparing cloud sync" }
        require(recipientUserId.isNotBlank()) { "A signed-in recipient account is required" }
        require(scopes.isNotEmpty() && scopes.all { it in LocalHealthScopeProjection.SUPPORTED_SCOPES })
        require(purpose.isNotBlank() && purpose.length <= 200) { "Explain why you want to sync this data" }
        require(passphrase.length >= 12) { "Use a sync passphrase of at least 12 characters" }

        consentStore.grant(scopes, purpose, recipientUserId)
        val prepared = mutableListOf<PreparedSyncScope>()
        val granted = mutableListOf<String>()
        try {
            scopes.sorted().forEach { scope ->
                remote.grantConsent(token, scope, purpose)
                granted += scope
                val existing = remote.getSnapshot(token, scope)
                val revision = existing?.revision ?: 0L
                backupManager.stageSyncOutbox(scope, passphrase, purpose, revision)
                prepared += PreparedSyncScope(
                    scope = scope,
                    preview = backupManager.previewScope(scope),
                    currentRemoteRevision = revision,
                    replacesExistingCopy = existing != null
                )
            }
            return ManualSyncPreparation(
                recipientUserId = recipientUserId,
                purpose = purpose.trim(),
                policyVersion = CloudSyncConsentPolicy.CURRENT_POLICY_VERSION,
                scopes = prepared
            )
        } catch (error: Throwable) {
            consentStore.revoke()
            granted.forEach { scope ->
                runCatching { remote.revokeConsent(token, scope) }
                backupManager.removeSyncOutboxForScope(scope)
            }
            throw error
        }
    }

    suspend fun uploadPrepared(
        token: String,
        recipientUserId: String,
        scopes: Set<String>,
        confirmedReplacementScopes: Set<String>
    ): ManualSyncResult {
        val consent = consentStore.read()
        check(consent.recipientUserId == recipientUserId) { "The signed-in account differs from the consent recipient" }
        check(consent.policyVersion == CloudSyncConsentPolicy.CURRENT_POLICY_VERSION && consent.revokedAt == null) {
            "Cloud sync consent is no longer active"
        }
        require(scopes.isNotEmpty() && scopes.all { it in LocalHealthScopeProjection.SUPPORTED_SCOPES })
        val uploaded = mutableListOf<CloudSyncReceipt>()
        scopes.sorted().forEach { scope ->
            check(CloudSyncConsentPolicy.permits(consent, scope)) { "No active consent for $scope" }
            val entry = backupManager.pendingSyncOutbox().firstOrNull { it.scope == scope }
                ?: error("No prepared encrypted upload exists for $scope")
            check(entry.purpose == consent.purpose && entry.policyVersion == consent.policyVersion) {
                "Prepared upload no longer matches the active consent"
            }
            val remoteCopy = remote.getSnapshot(token, scope)
            if (remoteCopy != null) {
                check(scope in confirmedReplacementScopes) {
                    "A cloud copy already exists for $scope; explicit replacement confirmation is required"
                }
                check(remoteCopy.revision == entry.expectedRevision) {
                    "Cloud copy changed after preview; prepare and review it again"
                }
            }
            val receipt = remote.upload(token, entry)
            backupManager.removeSyncOutbox(entry.idempotencyKey)
            uploaded += receipt
        }
        return ManualSyncResult(recipientUserId, uploaded)
    }

    /** Revokes future uploads and clears local pending ciphertext; remote copies remain until separately deleted. */
    suspend fun revokeAll(token: String) {
        val consent = consentStore.read()
        consentStore.revoke()
        val scopes = consent.scopes
        scopes.forEach { scope ->
            backupManager.removeSyncOutboxForScope(scope)
            remote.revokeConsent(token, scope)
        }
    }

    /** Remote deletion is intentionally separate from revoking consent. */
    suspend fun deleteRemoteCopy(token: String, scope: String, expectedRevision: Long) {
        remote.deleteRemoteSnapshot(token, scope, expectedRevision)
    }
}
