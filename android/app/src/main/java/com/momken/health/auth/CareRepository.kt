package com.momken.health.auth

import com.momken.health.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class CareItem(
    val id: String = "", val title: String, val status: String = "active", val createdAt: String = "",
    val startsAt: String = "", val dueAt: String = "", val visitType: String = "",
    val medicationName: String = "", val dose: String = "", val frequency: String = "",
    val metric: String = "", val value: Double = 0.0, val unit: String = "", val source: String = "", val notes: String = ""
)

class CareRepository(private val client: OkHttpClient = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()) {
    suspend fun list(token: String, kind: String): List<CareItem> = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url(kind)).header("Authorization", "Bearer $token").get().build()
        client.newCall(req).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (response.code != 200) throw ApiException(response.code, errorCode(raw))
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val j = array.getJSONObject(i)
                CareItem(j.optString("id"), j.optString("title"), j.optString("status"), j.optString("created_at"), j.optString("starts_at"), j.optString("due_at"), j.optString("visit_type"), j.optString("medication_name"), j.optString("dose"), j.optString("frequency"), j.optString("metric"), j.optDouble("value"), j.optString("unit"), j.optString("source"), j.optString("notes"))
            }
        }
    }

    suspend fun create(token: String, kind: String, payload: JSONObject): CareItem = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url(kind)).header("Authorization", "Bearer $token").post(payload.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (response.code != 201) throw ApiException(response.code, errorCode(raw))
            val j = JSONObject(raw)
            CareItem(j.optString("id"), j.optString("title"), j.optString("status"), j.optString("created_at"), j.optString("starts_at"), j.optString("due_at"), j.optString("visit_type"), j.optString("medication_name"), j.optString("dose"), j.optString("frequency"), j.optString("metric"), j.optDouble("value"), j.optString("unit"), j.optString("source"), j.optString("notes"))
        }
    }

    suspend fun update(token: String, kind: String, id: String, payload: JSONObject): CareItem = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url(kind) + "/" + id).header("Authorization", "Bearer $token").put(payload.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response ->
            val raw = response.body.string().orEmpty(); if (response.code != 200) throw ApiException(response.code, errorCode(raw))
            val j = JSONObject(raw); CareItem(j.optString("id"), j.optString("title"), j.optString("status"), j.optString("created_at"), j.optString("starts_at"), j.optString("due_at"), j.optString("visit_type"), j.optString("medication_name"), j.optString("dose"), j.optString("frequency"), j.optString("metric"), j.optDouble("value"), j.optString("unit"), j.optString("source"), j.optString("notes"))
        }
    }

    suspend fun delete(token: String, kind: String, id: String) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url(kind) + "/" + id).header("Authorization", "Bearer $token").delete().build()
        client.newCall(req).execute().use { response -> if (response.code != 204) throw ApiException(response.code, errorCode(response.body.string().orEmpty())) }
    }

    private fun url(kind: String) = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/" + kind
    private fun errorCode(raw: String) = runCatching { JSONObject(raw).optString("error", "request_failed") }.getOrDefault("request_failed")
    private val JSON = "application/json; charset=utf-8".toMediaType()
}
