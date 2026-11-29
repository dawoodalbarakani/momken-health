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

class AuthRepository(private val sessions: SessionStore, private val client: OkHttpClient = defaultClient()) {
    suspend fun requestOtp(phone: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("phone", phone).toString()
        execute("/v1/auth/otp/request", body) { response ->
            if (response.code != 202) throw ApiException(response.code, errorCode(response.body))
        }
    }

    suspend fun verifyOtp(phone: String, code: String): UserSession = withContext(Dispatchers.IO) {
        val body = JSONObject().put("phone", phone).put("code", code).toString()
        var result: UserSession? = null
        execute("/v1/auth/otp/verify", body) { response ->
            if (response.code != 200) throw ApiException(response.code, errorCode(response.body))
            val json = JSONObject(response.body)
            result = UserSession(json.getString("access_token"), json.getString("expires_at"), json.getString("user_id"))
        }
        result!!.also(sessions::save)
    }

    suspend fun logout(token: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/auth/logout")
            .header("Authorization", "Bearer $token")
            .post(ByteArray(0).toRequestBody())
            .build()
        client.newCall(request).execute().use {
            if (it.code != 200) throw ApiException(it.code, "logout_failed")
        }
    }

    private inline fun execute(path: String, payload: String, consume: (ApiResponse) -> Unit) {
        val request = Request.Builder()
            .url(BuildConfig.API_BASE_URL.trimEnd('/') + path)
            .post(payload.toRequestBody(JSON))
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            consume(ApiResponse(response.code, response.body.string().orEmpty()))
        }
    }

    private fun errorCode(body: String): String =
        runCatching { JSONObject(body).optString("error", "request_failed") }.getOrDefault("request_failed")

    private data class ApiResponse(val code: Int, val body: String)
    private val JSON = "application/json; charset=utf-8".toMediaType()

    companion object {
        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

class ApiException(val status: Int, val apiCode: String) : IOException(
    when (apiCode) {
        "invalid_phone" -> "رقم الهاتف غير صحيح"
        "invalid_or_expired_code" -> "رمز التحقق غير صحيح أو انتهت صلاحيته"
        "too_many_attempts", "too_many_requests" -> "محاولات كثيرة. حاول لاحقًا"
        "otp_delivery_unavailable" -> "خدمة الرسائل غير مفعّلة حاليًا"
        else -> "تعذّر الاتصال بالخادم ($status)"
    }
)