package com.momken.health.auth

import android.content.Context
import java.time.Instant

data class CloudSyncConsent(
    val grantedAt: String? = null,
    val policyVersion: Int = 0,
    val scopes: Set<String> = emptySet(),
    val revokedAt: String? = null,
    val purpose: String = "",
    val recipientUserId: String = ""
)

object CloudSyncConsentPolicy {
    const val CURRENT_POLICY_VERSION = 3
    val ALLOWED_SCOPES = setOf("profile", "medical_records", "medications", "appointments", "measurements", "reminders", "care_plans", "journal", "activity", "health_connect")

    fun permits(consent: CloudSyncConsent, scope: String, currentPolicyVersion: Int = CURRENT_POLICY_VERSION): Boolean =
        consent.grantedAt != null && consent.revokedAt == null && consent.policyVersion == currentPolicyVersion && consent.purpose.isNotBlank() &&
            scope in ALLOWED_SCOPES && scope in consent.scopes
}

interface LocalSyncConsentStore {
    fun read(): CloudSyncConsent
    fun grant(scopes: Set<String>, purpose: String, recipientUserId: String)
    fun revoke()
}

/** Stores only the consent decision; it never starts a sync operation. */
class AndroidCloudSyncConsentStore(context: Context) : LocalSyncConsentStore {
    private val prefs = context.getSharedPreferences("momken-health-cloud-consent", Context.MODE_PRIVATE)

    override fun read(): CloudSyncConsent = CloudSyncConsent(
        grantedAt = prefs.getString("granted_at", null),
        policyVersion = prefs.getInt("policy_version", 0),
        scopes = prefs.getStringSet("scopes", emptySet())?.toSet().orEmpty(),
        revokedAt = prefs.getString("revoked_at", null),
        purpose = prefs.getString("purpose", "").orEmpty(),
        recipientUserId = prefs.getString("recipient_user_id", "").orEmpty()
    )

    fun grant(scopes: Set<String>) = grant(scopes, "Health Connect", "")

    override fun grant(scopes: Set<String>, purpose: String, recipientUserId: String) {
        require(scopes.isNotEmpty() && scopes.all { it in CloudSyncConsentPolicy.ALLOWED_SCOPES })
        require(purpose.isNotBlank() && purpose.length <= 200)
        prefs.edit().putString("granted_at", Instant.now().toString()).putInt("policy_version", CloudSyncConsentPolicy.CURRENT_POLICY_VERSION)
            .putStringSet("scopes", scopes.toSet()).putString("purpose", purpose.trim())
            .putString("recipient_user_id", recipientUserId).remove("revoked_at").apply()
    }

    override fun revoke() {
        prefs.edit().putString("revoked_at", Instant.now().toString()).apply()
    }
}
