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

data class PatientProfile(
    val userId: String = "", val fullName: String = "", val dateOfBirth: String = "", val sex: String = "", val bloodType: String = "",
    val heightCm: String = "", val weightKg: String = "", val emergencyContactName: String = "", val emergencyContactPhone: String = "",
    val allergies: String = "", val conditions: String = ""
)

data class HealthMeasurement(val value:Double,val unit:String,val measuredAt:String,val source:String="")
data class HealthMeasurementPoint(val metric:String,val value:Double,val unit:String,val measuredAt:String,val source:String)
data class HealthDashboard(
    val hasProfile:Boolean=false,val fullName:String="",val bloodType:String="",val heightCm:Double?=null,val weightKg:Double?=null,val bmi:Double?=null,
    val allergies:String="",val conditions:String="",val medicalRecordCount:Int=0,val latestMeasurementAt:String="",val measurements:Map<String,HealthMeasurement> = emptyMap(),val measurementHistory:List<HealthMeasurementPoint> = emptyList()
)
data class MedicalRecord(val id:String,val title:String,val recordType:String,val facility:String,val clinician:String,val date:String,val summary:String)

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

    suspend fun getIdentityRoles(token: String): List<String> = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/me")
            .header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (response.code != 200) throw ApiException(response.code, errorCode(raw))
            val roles = JSONObject(raw).optJSONArray("roles") ?: org.json.JSONArray()
            (0 until roles.length()).map { roles.optString(it) }
        }
    }

    suspend fun getPatientProfile(token: String): PatientProfile = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/profile")
            .header("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body.string().orEmpty()
            if (response.code != 200) throw ApiException(response.code, errorCode(body))
            val j = JSONObject(body)
            PatientProfile(j.optString("user_id"), j.optString("full_name"), j.optString("date_of_birth"), j.optString("sex"), j.optString("blood_type"),
                if (j.isNull("height_cm")) "" else j.optString("height_cm"), if (j.isNull("weight_kg")) "" else j.optString("weight_kg"),
                j.optString("emergency_contact_name"), j.optString("emergency_contact_phone"), j.optString("allergies"), j.optString("conditions"))
        }
    }

    suspend fun savePatientProfile(token: String, p: PatientProfile): PatientProfile = withContext(Dispatchers.IO) {
        val body = JSONObject().put("full_name",p.fullName).put("date_of_birth",p.dateOfBirth).put("sex",p.sex).put("blood_type",p.bloodType)
            .put("height_cm",p.heightCm.toDoubleOrNull() ?: JSONObject.NULL).put("weight_kg",p.weightKg.toDoubleOrNull() ?: JSONObject.NULL)
            .put("emergency_contact_name",p.emergencyContactName).put("emergency_contact_phone",p.emergencyContactPhone)
            .put("allergies",p.allergies).put("conditions",p.conditions).toString()
        val request = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/profile")
            .header("Authorization", "Bearer $token").header("Accept", "application/json").put(body.toRequestBody(JSON)).build()
        client.newCall(request).execute().use { response ->
            val raw=response.body.string().orEmpty(); if(response.code!=200) throw ApiException(response.code,errorCode(raw))
            val j=JSONObject(raw); p.copy(userId=j.optString("user_id"))
        }
    }

    suspend fun getDashboard(token:String):HealthDashboard = withContext(Dispatchers.IO) {
        val request=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/patient/dashboard").header("Authorization","Bearer $token").get().build()
        client.newCall(request).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val j=JSONObject(raw)
            HealthDashboard(j.optBoolean("has_profile"),j.optString("full_name"),j.optString("blood_type"),j.nullableDouble("height_cm"),j.nullableDouble("weight_kg"),j.nullableDouble("bmi"),j.optString("allergies"),j.optString("conditions"),j.optInt("medical_record_count"),j.optString("latest_measurement_at"), j.optJSONObject("measurements")?.let { obj -> obj.keys().asSequence().associateWith { key -> val m=obj.getJSONObject(key); HealthMeasurement(m.optDouble("value"),m.optString("unit"),m.optString("measured_at"),m.optString("source")) } } ?: emptyMap(), j.optJSONArray("measurement_history")?.let { a -> (0 until a.length()).map { i -> val m=a.getJSONObject(i); HealthMeasurementPoint(m.optString("metric"),m.optDouble("value"),m.optString("unit"),m.optString("measured_at"),m.optString("source")) } } ?: emptyList()) }
    }
    suspend fun getMedicalRecords(token:String):List<MedicalRecord> = withContext(Dispatchers.IO) {
        val request=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/patient/records").header("Authorization","Bearer $token").get().build()
        client.newCall(request).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val a=org.json.JSONArray(raw);(0 until a.length()).map { i->val j=a.getJSONObject(i);MedicalRecord(j.optString("id"),j.optString("title"),j.optString("record_type"),j.optString("facility"),j.optString("clinician"),j.optString("record_date"),j.optString("summary")) } }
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
        "otp_delivery_failed" -> "تعذّر إرسال رمز التحقق عبر WhatsApp. حاول لاحقًا."
        else -> "تعذّر الاتصال بالخادم ($status)"
    }
)

private fun JSONObject.nullableDouble(key:String):Double? = if(isNull(key)||!has(key)) null else optDouble(key)
