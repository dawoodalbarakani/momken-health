package com.momken.health.healthconnect

import com.momken.health.BuildConfig
import com.momken.health.auth.ApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class HealthConnectCloudStatus(
    val enabled: Boolean,
    val recordCount: Int,
    val lastSyncedAt: String = ""
)

data class HealthConnectSyncResult(val inserted: Int, val updated: Int, val total: Int)
data class HealthConnectCloudRecord(val recordId: String, val metric: String, val value: Double, val unit: String, val recordedAt: String, val sourcePackage: String)

class HealthConnectSyncRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    suspend fun status(token: String): HealthConnectCloudStatus = withContext(Dispatchers.IO) {
        val response = call(token, "", "GET")
        response.toCloudStatus()
    }

    suspend fun records(token: String): List<HealthConnectCloudRecord> = withContext(Dispatchers.IO) {
        val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/health-connect/records"
        val request = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (!response.isSuccessful) {
                val code = runCatching { JSONObject(raw).optString("error", "request_failed") }.getOrDefault("request_failed")
                throw ApiException(response.code, code)
            }
            val array = JSONArray(raw)
            (0 until array.length()).map { index -> array.getJSONObject(index).let { item ->
                HealthConnectCloudRecord(item.optString("record_id"), item.optString("metric"), item.optDouble("value"), item.optString("unit"), item.optString("recorded_at"), item.optString("source_package"))
            } }
        }
    }

    suspend fun enableConsent(token: String): HealthConnectCloudStatus = withContext(Dispatchers.IO) {
        call(token, "/consent", "POST", JSONObject().put("enabled", true)).toCloudStatus()
    }

    suspend fun revokeConsent(token: String): HealthConnectCloudStatus = withContext(Dispatchers.IO) {
        call(token, "/consent", "DELETE")
        HealthConnectCloudStatus(enabled = false, recordCount = 0)
    }

    suspend fun sync(token: String, records: List<HealthConnectSyncRecord>): HealthConnectSyncResult = withContext(Dispatchers.IO) {
        if (records.isEmpty()) return@withContext HealthConnectSyncResult(0, 0, 0)
        var inserted = 0
        var updated = 0
        var total = 0
        records.chunked(100).forEach { batch ->
            val payload = JSONObject().put("records", JSONArray().apply {
                batch.forEach { record ->
                    put(JSONObject()
                        .put("record_id", record.recordId)
                        .put("metric", record.metric)
                        .put("value", record.value)
                        .put("unit", record.unit)
                        .put("recorded_at", record.recordedAt.toString())
                        .put("source_package", record.sourcePackage))
                }
            })
            val json = call(token, "/sync", "POST", payload)
            inserted += json.optInt("inserted")
            updated += json.optInt("updated")
            total = json.optInt("total")
        }
        HealthConnectSyncResult(inserted, updated, total)
    }

    private fun call(token: String, suffix: String, method: String, payload: JSONObject? = null): JSONObject {
        val url = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/health-connect" + suffix
        val builder = Request.Builder().url(url).header("Authorization", "Bearer $token")
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            else -> builder.method(method, (payload ?: JSONObject()).toString().toRequestBody(JSON))
        }
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (!response.isSuccessful) {
                val code = runCatching { JSONObject(raw).optString("error", "request_failed") }.getOrDefault("request_failed")
                throw ApiException(response.code, code)
            }
            return if (raw.isBlank()) JSONObject() else JSONObject(raw)
        }
    }

    private fun JSONObject.toCloudStatus() = HealthConnectCloudStatus(
        enabled = optBoolean("enabled"),
        recordCount = optInt("record_count"),
        lastSyncedAt = optString("last_synced_at")
    )

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
