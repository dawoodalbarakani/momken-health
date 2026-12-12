package com.momken.health.auth

import com.momken.health.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class CloudSyncSnapshot(
    val scope: String,
    val revision: Long,
    val encryptedPayload: String,
    val sha256: String,
    val purpose: String,
    val updatedAt: String
)

data class CloudSyncReceipt(
    val scope: String,
    val revision: Long,
    val sha256: String,
    val purpose: String,
    val updatedAt: String
)

class CloudSyncConflictException(val currentRevision: Long) : IOException("Cloud copy changed; review the new revision before retrying")
class CloudSyncConsentRequiredException : IOException("Active cloud-sync consent is required for this scope")

interface ManualSyncRemote {
    suspend fun grantConsent(token: String, scope: String, purpose: String)
    suspend fun getSnapshot(token: String, scope: String): CloudSyncSnapshot?
    suspend fun upload(token: String, entry: LocalSyncOutboxEntry): CloudSyncReceipt
    suspend fun revokeConsent(token: String, scope: String)
    suspend fun deleteRemoteSnapshot(token: String, scope: String, expectedRevision: Long)
}

/** Explicit user-invoked API client. It never schedules work or starts network requests on its own. */
class ManualSyncRepository(client: OkHttpClient? = null) : ManualSyncRemote {
    private val client: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        client ?: OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS).build()
    }
    private val baseUrl get() = BuildConfig.API_BASE_URL.trimEnd('/')
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    override suspend fun grantConsent(token: String, scope: String, purpose: String) = withContext(Dispatchers.IO) {
        require(scope in LocalHealthScopeProjection.SUPPORTED_SCOPES)
        val body = JSONObject().put("purpose", purpose.trim())
            .put("policy_version", CloudSyncConsentPolicy.CURRENT_POLICY_VERSION).toString()
        val request = Request.Builder().url("$baseUrl/v1/patient/sync/$scope/consent")
            .header("Authorization", "Bearer $token").post(body.toRequestBody(jsonType)).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code != 200) throw apiError(response.code, raw)
        }
    }

    override suspend fun getSnapshot(token: String, scope: String): CloudSyncSnapshot? = withContext(Dispatchers.IO) {
        require(scope in LocalHealthScopeProjection.SUPPORTED_SCOPES)
        val request = Request.Builder().url("$baseUrl/v1/patient/sync/$scope")
            .header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code == 404) return@withContext null
            if (response.code != 200) throw apiError(response.code, raw)
            val json = JSONObject(raw)
            CloudSyncSnapshot(json.getString("scope"), json.getLong("revision"), json.getString("encrypted_payload"),
                json.getString("sha256"), json.optString("purpose"), json.optString("updated_at"))
        }
    }

    override suspend fun upload(token: String, entry: LocalSyncOutboxEntry): CloudSyncReceipt = withContext(Dispatchers.IO) {
        require(entry.scope in LocalHealthScopeProjection.SUPPORTED_SCOPES)
        require(entry.policyVersion == CloudSyncConsentPolicy.CURRENT_POLICY_VERSION)
        val body = JSONObject().put("idempotency_key", entry.idempotencyKey)
            .put("expected_revision", entry.expectedRevision).put("encrypted_payload", entry.encryptedPayload)
            .put("sha256", entry.sha256).put("policy_version", entry.policyVersion).toString()
        val request = Request.Builder().url("$baseUrl/v1/patient/sync/${entry.scope}")
            .header("Authorization", "Bearer $token").put(body.toRequestBody(jsonType)).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code != 200) throw apiError(response.code, raw)
            val json = JSONObject(raw)
            CloudSyncReceipt(json.getString("scope"), json.getLong("revision"), json.getString("sha256"),
                json.optString("purpose"), json.optString("updated_at"))
        }
    }

    override suspend fun revokeConsent(token: String, scope: String) = withContext(Dispatchers.IO) {
        require(scope in LocalHealthScopeProjection.SUPPORTED_SCOPES)
        val request = Request.Builder().url("$baseUrl/v1/patient/sync/$scope/consent")
            .header("Authorization", "Bearer $token").delete().build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code != 204) throw apiError(response.code, raw)
        }
    }

    /** Remote deletion is a separate explicit operation; revoking consent never calls this. */
    override suspend fun deleteRemoteSnapshot(token: String, scope: String, expectedRevision: Long) = withContext(Dispatchers.IO) {
        require(scope in LocalHealthScopeProjection.SUPPORTED_SCOPES && expectedRevision > 0)
        val body = JSONObject().put("expected_revision", expectedRevision).toString()
        val request = Request.Builder().url("$baseUrl/v1/patient/sync/$scope")
            .header("Authorization", "Bearer $token").delete(body.toRequestBody(jsonType)).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (response.code != 204) throw apiError(response.code, raw)
        }
    }

    private fun apiError(status: Int, body: String): IOException {
        val code = runCatching { JSONObject(body).optString("error", "sync_failed") }.getOrDefault("sync_failed")
        return when {
            status == 403 || code == "sync_consent_required" -> CloudSyncConsentRequiredException()
            status == 409 && code == "revision_conflict" -> CloudSyncConflictException(
                runCatching { JSONObject(body).optLong("current_revision", -1) }.getOrDefault(-1)
            )
            else -> ApiException(status, code)
        }
    }
}
