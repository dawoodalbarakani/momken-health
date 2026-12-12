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

data class GoalProgressEntry(val id: String, val goalId: String, val value: Double, val unit: String, val source: String, val note: String, val recordedAt: String)

data class ProviderProfile(val id: String, val displayName: String, val specialty: String, val facilityName: String, val location: String, val bio: String, val visitModes: String)
data class AvailabilitySlot(val id: String, val providerId: String, val startsAt: String, val endsAt: String, val visitModes: String, val status: String = "available")
data class AppointmentBooking(val id: String, val providerId: String, val providerName: String, val specialty: String, val facilityName: String, val location: String, val slotId: String, val startsAt: String, val endsAt: String, val visitType: String, val visitMode: String, val notes: String, val status: String)

data class CareItem(
    val id: String = "", val title: String, val status: String = "active", val createdAt: String = "",
    val startsAt: String = "", val dueAt: String = "", val visitType: String = "",
    val providerName: String = "", val providerSpecialty: String = "", val facilityName: String = "", val location: String = "", val visitMode: String = "",
    val medicationName: String = "", val dose: String = "", val frequency: String = "",
    val metric: String = "", val value: Double = 0.0, val unit: String = "", val source: String = "", val notes: String = "", val goalType: String = "", val targetValue: Double = 0.0, val currentValue: Double = 0.0
)

class CareRepository(client: OkHttpClient? = null) {
    private val client: OkHttpClient by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        client ?: OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    }
    suspend fun list(token: String, kind: String): List<CareItem> = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        vault.read().careItems[kind].orEmpty().sortedByDescending { it.createdAt }
    }

    suspend fun create(token: String, kind: String, payload: JSONObject): CareItem = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        val item = payload.toLocalCareItem()
        vault.update { snapshot -> snapshot.copy(careItems = snapshot.careItems + (kind to (snapshot.careItems[kind].orEmpty() + item))) }
        item
    }

    suspend fun update(token: String, kind: String, id: String, payload: JSONObject): CareItem = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        var updated: CareItem? = null
        vault.update { snapshot ->
            val items = snapshot.careItems[kind].orEmpty().map { current ->
                if (current.id != id) current else current.mergeLocalPayload(payload).also { updated = it }
            }
            snapshot.copy(careItems = snapshot.careItems + (kind to items))
        }
        updated ?: throw NoSuchElementException("السجل المحلي غير موجود")
    }

    suspend fun searchProviders(token: String, query: String = "", location: String = ""): List<ProviderProfile> = withContext(Dispatchers.IO) {
        val base = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/providers"
        val url = base + "?q=" + java.net.URLEncoder.encode(query, "UTF-8") + "&location=" + java.net.URLEncoder.encode(location, "UTF-8")
        val req = Request.Builder().url(url).header("Authorization", "Bearer $token").get().build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty(); if(response.code!=200) throw ApiException(response.code,errorCode(raw)); val a=JSONArray(raw); (0 until a.length()).map { i -> val j=a.getJSONObject(i); ProviderProfile(j.optString("id"),j.optString("display_name"),j.optString("specialty"),j.optString("facility_name"),j.optString("location"),j.optString("bio"),j.optString("visit_modes")) } }
    }

    suspend fun listProviderSlots(token: String, providerId: String, from: String, to: String): List<AvailabilitySlot> = withContext(Dispatchers.IO) {
        val url=BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/patient/providers/"+providerId+"/slots?from="+java.net.URLEncoder.encode(from,"UTF-8")+"&to="+java.net.URLEncoder.encode(to,"UTF-8")
        val req=Request.Builder().url(url).header("Authorization","Bearer $token").get().build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val a=JSONArray(raw);(0 until a.length()).map{i->val j=a.getJSONObject(i);AvailabilitySlot(j.optString("id"),j.optString("provider_id"),j.optString("starts_at"),j.optString("ends_at"),j.optString("visit_modes"),j.optString("status", "available"))} }
    }

    suspend fun requestBooking(token: String, slotId: String, visitType: String, visitMode: String, notes: String = ""): AppointmentBooking = withContext(Dispatchers.IO) {
        val body = JSONObject().put("slot_id", slotId).put("visit_type", visitType).put("visit_mode", visitMode).put("notes", notes)
        val req = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/bookings").header("Authorization", "Bearer $token").post(body.toString().toRequestBody(JSON)).build()
        val booking = client.newCall(req).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (response.code != 201) throw ApiException(response.code, errorCode(raw))
            val j = JSONObject(raw)
            AppointmentBooking(j.optString("id"), j.optString("provider_id"), j.optString("provider_name"), j.optString("specialty"), j.optString("facility_name"), j.optString("location"), j.optString("slot_id"), j.optString("starts_at"), j.optString("ends_at"), j.optString("visit_type"), j.optString("visit_mode"), j.optString("notes"), j.optString("status"))
        }
        val vault = LocalHealthVaultRegistry.current ?: error("local vault unavailable")
        val item = CareItem(id = booking.id, title = booking.providerName.ifBlank { booking.specialty }, status = booking.status, createdAt = java.time.Instant.now().toString(),
            startsAt = booking.startsAt, dueAt = booking.endsAt, visitType = booking.visitType, providerName = booking.providerName, providerSpecialty = booking.specialty,
            facilityName = booking.facilityName, location = booking.location, visitMode = booking.visitMode, notes = booking.notes)
        vault.update { snapshot -> snapshot.copy(careItems = snapshot.careItems + ("appointments" to (snapshot.careItems["appointments"].orEmpty().filterNot { it.id == item.id } + item))) }
        booking
    }

    /** Booking history is read from the local vault; opening this screen never fetches health data. */
    suspend fun listBookings(token: String): List<AppointmentBooking> = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("local vault unavailable")
        vault.read().careItems["appointments"].orEmpty().map { item ->
            AppointmentBooking(item.id, "", item.providerName, item.providerSpecialty, item.facilityName, item.location, "", item.startsAt, item.dueAt, item.visitType, item.visitMode, item.notes, item.status)
        }.sortedByDescending { it.startsAt }
    }

    suspend fun cancelBooking(token: String, bookingId: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().put("status", "cancelled")
        val request = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/bookings/" + bookingId + "/status")
            .header("Authorization", "Bearer $token").patch(body.toString().toRequestBody(JSON)).build()
        client.newCall(request).execute().use { response ->
            val raw = response.body.string().orEmpty()
            if (response.code != 200) throw ApiException(response.code, errorCode(raw))
        }
        val vault = LocalHealthVaultRegistry.current ?: error("local vault unavailable")
        var found = false
        vault.update { snapshot ->
            val items = snapshot.careItems["appointments"].orEmpty().map { item ->
                if (item.id == bookingId) item.copy(status = "cancelled").also { found = true } else item
            }
            snapshot.copy(careItems = snapshot.careItems + ("appointments" to items))
        }
        if (!found) throw NoSuchElementException("Local appointment not found")
    }

    suspend fun getClinicianProfile(token: String): ProviderProfile = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/clinician/profile").header("Authorization", "Bearer $token").get().build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty(); if(response.code!=200) throw ApiException(response.code,errorCode(raw)); val j=JSONObject(raw); ProviderProfile(j.optString("id"),j.optString("display_name"),j.optString("specialty"),j.optString("facility_name"),j.optString("location"),j.optString("bio"),j.optString("visit_modes")) }
    }

    suspend fun saveClinicianProfile(token: String, profile: ProviderProfile): ProviderProfile = withContext(Dispatchers.IO) {
        val body=JSONObject().put("display_name",profile.displayName).put("specialty",profile.specialty).put("facility_name",profile.facilityName).put("location",profile.location).put("bio",profile.bio).put("visit_modes",profile.visitModes)
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/profile").header("Authorization","Bearer $token").put(body.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val j=JSONObject(raw);ProviderProfile(j.optString("id"),j.optString("display_name"),j.optString("specialty"),j.optString("facility_name"),j.optString("location"),j.optString("bio"),j.optString("visit_modes")) }
    }

    suspend fun createClinicianSlot(token: String, startsAt: String, endsAt: String, visitModes: String): AvailabilitySlot = withContext(Dispatchers.IO) {
        val body=JSONObject().put("starts_at",startsAt).put("ends_at",endsAt).put("visit_modes",visitModes)
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/availability").header("Authorization","Bearer $token").post(body.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=201)throw ApiException(response.code,errorCode(raw));val j=JSONObject(raw);AvailabilitySlot(j.optString("id"),j.optString("provider_id"),j.optString("starts_at"),j.optString("ends_at"),j.optString("visit_modes"),j.optString("status", "available")) }
    }

    suspend fun listClinicianSlots(token: String, from: String, to: String): List<AvailabilitySlot> = withContext(Dispatchers.IO) {
        val url=BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/availability?from="+java.net.URLEncoder.encode(from,"UTF-8")+"&to="+java.net.URLEncoder.encode(to,"UTF-8")
        val req=Request.Builder().url(url).header("Authorization","Bearer $token").get().build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val a=JSONArray(raw);(0 until a.length()).map{i->val j=a.getJSONObject(i);AvailabilitySlot(j.optString("id"),j.optString("provider_id"),j.optString("starts_at"),j.optString("ends_at"),j.optString("visit_modes"),j.optString("status","available"))} }
    }

    suspend fun updateClinicianSlot(token: String, slotId: String, startsAt: String, endsAt: String, visitModes: String): AvailabilitySlot = withContext(Dispatchers.IO) {
        val body=JSONObject().put("starts_at",startsAt).put("ends_at",endsAt).put("visit_modes",visitModes)
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/availability/"+slotId).header("Authorization","Bearer $token").put(body.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val j=JSONObject(raw);AvailabilitySlot(j.optString("id"),j.optString("provider_id"),j.optString("starts_at"),j.optString("ends_at"),j.optString("visit_modes"),j.optString("status","available")) }
    }

    suspend fun blockClinicianSlot(token: String, slotId: String) = withContext(Dispatchers.IO) {
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/availability/"+slotId+"/block").header("Authorization","Bearer $token").post("{}".toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw)) }
    }

    suspend fun listClinicianBookings(token: String): List<AppointmentBooking> = withContext(Dispatchers.IO) {
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/bookings").header("Authorization","Bearer $token").get().build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw));val a=JSONArray(raw);(0 until a.length()).map{i->val j=a.getJSONObject(i);AppointmentBooking(j.optString("id"),j.optString("provider_id"),j.optString("provider_name"),j.optString("specialty"),j.optString("facility_name"),j.optString("location"),j.optString("slot_id"),j.optString("starts_at"),j.optString("ends_at"),j.optString("visit_type"),j.optString("visit_mode"),j.optString("notes"),j.optString("status"))} }
    }

    suspend fun updateClinicianBooking(token: String, bookingId: String, status: String) = withContext(Dispatchers.IO) {
        val body=JSONObject().put("status",status)
        val req=Request.Builder().url(BuildConfig.API_BASE_URL.trimEnd('/')+"/v1/clinician/bookings/"+bookingId).header("Authorization","Bearer $token").patch(body.toString().toRequestBody(JSON)).build()
        client.newCall(req).execute().use { response -> val raw=response.body.string().orEmpty();if(response.code!=200)throw ApiException(response.code,errorCode(raw)) }
    }

    suspend fun listProgress(token: String, goalId: String): List<GoalProgressEntry> = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("local vault unavailable")
        vault.read().goalProgress[goalId].orEmpty().sortedBy { it.recordedAt }
    }

    suspend fun addProgress(token: String, goalId: String, value: Double, unit: String, note: String = ""): GoalProgressEntry = withContext(Dispatchers.IO) {
        require(value >= 0.0 && value.isFinite())
        val vault = LocalHealthVaultRegistry.current ?: error("local vault unavailable")
        val entry = GoalProgressEntry(java.util.UUID.randomUUID().toString(), goalId, value, unit, "manual", note, java.time.Instant.now().toString())
        vault.update { snapshot ->
            val updatedGoals = snapshot.careItems["goals"].orEmpty().map { goal ->
                if (goal.id == goalId) goal.copy(currentValue = value) else goal
            }
            snapshot.copy(
                goalProgress = snapshot.goalProgress + (goalId to (snapshot.goalProgress[goalId].orEmpty() + entry)),
                careItems = snapshot.careItems + ("goals" to updatedGoals)
            )
        }
        entry
    }

    suspend fun delete(token: String, kind: String, id: String) = withContext(Dispatchers.IO) {
        val vault = LocalHealthVaultRegistry.current ?: error("التخزين الصحي المحلي غير مهيأ")
        vault.update { snapshot -> snapshot.copy(careItems = snapshot.careItems + (kind to snapshot.careItems[kind].orEmpty().filterNot { it.id == id })) }
    }

    private fun JSONObject.toLocalCareItem(): CareItem {
        val id = java.util.UUID.randomUUID().toString()
        return CareItem(id = id, title = optString("title"), status = optString("status", "active"), createdAt = java.time.Instant.now().toString(),
            startsAt = optString("starts_at"), dueAt = optString("due_at"), visitType = optString("visit_type"), providerName = optString("provider_name"),
            providerSpecialty = optString("provider_specialty"), facilityName = optString("facility_name"), location = optString("location"), visitMode = optString("visit_mode"),
            medicationName = optString("medication_name"), dose = optString("dose"), frequency = optString("frequency"), metric = optString("metric"), value = optDouble("value"),
            unit = optString("unit"), source = optString("source", "user_entered"), notes = optString("notes"), goalType = optString("goal_type"),
            targetValue = optDouble("target_value"), currentValue = optDouble("current_value"))
    }

    private fun CareItem.mergeLocalPayload(payload: JSONObject) = copy(
        title = payload.optString("title", title), status = payload.optString("status", status), startsAt = payload.optString("starts_at", startsAt),
        dueAt = payload.optString("due_at", dueAt), visitType = payload.optString("visit_type", visitType), providerName = payload.optString("provider_name", providerName),
        providerSpecialty = payload.optString("provider_specialty", providerSpecialty), facilityName = payload.optString("facility_name", facilityName),
        location = payload.optString("location", location), visitMode = payload.optString("visit_mode", visitMode), medicationName = payload.optString("medication_name", medicationName),
        dose = payload.optString("dose", dose), frequency = payload.optString("frequency", frequency), metric = payload.optString("metric", metric),
        value = if (payload.has("value")) payload.optDouble("value") else value, unit = payload.optString("unit", unit), source = payload.optString("source", source),
        notes = payload.optString("notes", notes), goalType = payload.optString("goal_type", goalType), targetValue = if (payload.has("target_value")) payload.optDouble("target_value") else targetValue,
        currentValue = if (payload.has("current_value")) payload.optDouble("current_value") else currentValue
    )

    private fun url(kind: String) = BuildConfig.API_BASE_URL.trimEnd('/') + "/v1/patient/" + kind
    private fun errorCode(raw: String) = runCatching { JSONObject(raw).optString("error", "request_failed") }.getOrDefault("request_failed")
    private val JSON = "application/json; charset=utf-8".toMediaType()
}
