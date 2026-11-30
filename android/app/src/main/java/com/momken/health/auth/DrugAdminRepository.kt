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

data class DrugSourceAdmin(val id:String,val name:String,val country:String,val url:String,val trust:String,val active:Boolean,val version:String,val checked:String,val notes:String,val evidenceUrl:String,val verificationNotes:String)
data class DrugImportAdmin(val id:String,val source:String,val country:String,val version:String,val checksum:String,val status:String,val products:Int,val reason:String)
class DrugAdminRepository(private val client:OkHttpClient=OkHttpClient()) {
 private suspend fun call(token:String,path:String,method:String="GET",json:String?=null):String=withContext(Dispatchers.IO){val b=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+path).header("Authorization","Bearer $token");if(method!="GET") b.method(method,(json?:"{}").toRequestBody("application/json".toMediaType())) else b.get();client.newCall(b.build()).execute().use{val body=it.body.string().orEmpty();if(!it.isSuccessful)throw ApiException(it.code,runCatching{JSONObject(body).optString("error")}.getOrDefault("request_failed"));body}}
 suspend fun sources(token:String)=JSONArray(call(token,"/v1/admin/drugs/sources")).let{a->(0 until a.length()).map{a.getJSONObject(it).let{j->DrugSourceAdmin(j.optString("id"),j.optString("name"),j.optString("country_code"),j.optString("base_url"),j.optString("trust_level"),j.optBoolean("active"),j.optString("source_version"),j.optString("last_checked_at"),j.optString("notes"),j.optString("verification_evidence_url"),j.optString("verification_notes"))}}}
 suspend fun imports(token:String)=JSONArray(call(token,"/v1/admin/drugs/imports")).let{a->(0 until a.length()).map{a.getJSONObject(it).let{j->DrugImportAdmin(j.optString("id"),j.optString("source"),j.optString("country_code"),j.optString("source_version"),j.optString("checksum_sha256"),j.optString("status"),j.optInt("product_count"),j.optString("rejection_reason"))}}}
 suspend fun stageImport(token:String,sourceId:String,country:String,version:String,payload:JSONArray):String = call(token,"/v1/admin/drugs/imports","POST",JSONObject().put("source_id",sourceId).put("country_code",country).put("source_version",version).put("payload",JSONObject().put("products",payload)).toString())
 suspend fun importDetail(token:String,id:String):JSONObject = JSONObject(call(token,"/v1/admin/drugs/imports/$id"))
 suspend fun approveSource(token:String,id:String,evidenceUrl:String,notes:String)=call(token,"/v1/admin/drugs/sources/$id/approve","PATCH",JSONObject().put("evidence_url",evidenceUrl).put("verification_notes",notes).toString())
 suspend fun approveImport(token:String,id:String)=call(token,"/v1/admin/drugs/imports/$id/approve","PATCH")
 suspend fun rejectImport(token:String,id:String,reason:String)=call(token,"/v1/admin/drugs/imports/$id/reject","PATCH",JSONObject().put("reason",reason).toString())
}
