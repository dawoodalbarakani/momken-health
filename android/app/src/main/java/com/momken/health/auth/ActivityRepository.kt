package com.momken.health.auth

import com.momken.health.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

data class PatientActivityEvent(val id:String,val type:String,val entity:String,val summaryAr:String,val summaryEn:String,val occurredAt:String)
class ActivityRepository(private val client:OkHttpClient=OkHttpClient.Builder().connectTimeout(10,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS).build()) {
    suspend fun list(token:String):List<PatientActivityEvent> = withContext(Dispatchers.IO) {
        val request=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/patient/activity").header("Authorization","Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val raw=response.body.string().orEmpty(); if(response.code!=200) throw ApiException(response.code,"activity_load_failed")
            val array=JSONArray(raw); (0 until array.length()).map { i -> val j=array.getJSONObject(i); PatientActivityEvent(j.optString("id"),j.optString("event_type"),j.optString("entity_type"),j.optString("summary_ar"),j.optString("summary_en"),j.optString("occurred_at")) }
        }
    }
}
