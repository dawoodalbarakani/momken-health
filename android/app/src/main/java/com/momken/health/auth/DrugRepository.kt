package com.momken.health.auth

import com.momken.health.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class DrugIngredient(val name:String,val amount:String)
data class DrugProduct(val id:String,val brandAr:String,val brandEn:String,val genericAr:String,val genericEn:String,val form:String,val route:String,val strength:String,val manufacturerAr:String,val manufacturerEn:String,val instructionsAr:String,val instructionsEn:String,val warningsAr:String,val warningsEn:String,val source:String,val verifiedAt:String,val trusted:Boolean,val ingredients:List<DrugIngredient>)
class DrugRepository(client:OkHttpClient?=null) {
 private val client:OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) { client ?: OkHttpClient.Builder().connectTimeout(10,TimeUnit.SECONDS).readTimeout(15,TimeUnit.SECONDS).build() }
 private fun parse(j:JSONObject)=DrugProduct(j.optString("id"),j.optString("brand_name_ar"),j.optString("brand_name_en"),j.optString("generic_name_ar"),j.optString("generic_name_en"),j.optString("dosage_form"),j.optString("route"),j.optString("strength"),j.optString("manufacturer_ar"),j.optString("manufacturer_en"),j.optString("usage_instructions_ar"),j.optString("usage_instructions_en"),j.optString("warnings_ar"),j.optString("warnings_en"),j.optString("source_name"),j.optString("verified_at"),j.optBoolean("trusted_source"),j.optJSONArray("ingredients").let { a -> if(a==null) emptyList() else (0 until a.length()).map { i -> a.getJSONObject(i).let { DrugIngredient(it.optString("name"),it.optString("amount")) } } })
 private suspend fun request(token:String,path:String):String=withContext(Dispatchers.IO){val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+path).header("Authorization","Bearer $token").get().build();client.newCall(req).execute().use { val body=it.body.string().orEmpty();if(!it.isSuccessful) throw ApiException(it.code,runCatching{JSONObject(body).optString("error")}.getOrDefault("request_failed"));body }}
 suspend fun search(token:String,q:String)=JSONArray(request(token,"/v1/drugs/search?q="+URLEncoder.encode(q,"UTF-8"))).let { a -> (0 until a.length()).map { parse(a.getJSONObject(it)) } }
 suspend fun barcode(token:String,code:String)=parse(JSONObject(request(token,"/v1/drugs/barcode/$code")))
 suspend fun alternatives(token:String,id:String)=JSONArray(request(token,"/v1/drugs/$id/alternatives")).let { a -> (0 until a.length()).map { parse(a.getJSONObject(it)) } }
}
