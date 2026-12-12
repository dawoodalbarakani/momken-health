package com.momken.health.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-GCM envelope helper for the local vault; the key itself remains in Android Keystore. */
object LocalHealthVaultCrypto {
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(plaintext: ByteArray, key: SecretKey): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(plaintext)
    }

    fun decrypt(payload: ByteArray, key: SecretKey): ByteArray {
        require(payload.size > IV_BYTES) { "Encrypted vault is invalid" }
        val iv = payload.copyOfRange(0, IV_BYTES)
        val ciphertext = payload.copyOfRange(IV_BYTES, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }
}

/** Device-owned snapshot. It is never uploaded by this store. */
data class LocalHealthAttachment(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAt: String,
    val linkedRecordId: String? = null
)

data class LocalSyncOutboxEntry(
    val idempotencyKey: String,
    val scope: String,
    val expectedRevision: Long,
    val encryptedPayload: String,
    val sha256: String,
    val purpose: String,
    val policyVersion: Int,
    val createdAt: String
)

data class LocalHealthSnapshot(
    val profile: PatientProfile = PatientProfile(userId = "local-device"),
    val dashboard: HealthDashboard = HealthDashboard(),
    val records: List<MedicalRecord> = emptyList(),
    val onboardingComplete: Boolean = false,
    val careItems: Map<String, List<CareItem>> = emptyMap(),
    val journalEntries: List<JournalEntry> = emptyList(),
    val attachments: List<LocalHealthAttachment> = emptyList(),
    val goalProgress: Map<String, List<GoalProgressEntry>> = emptyMap(),
    val syncOutbox: List<LocalSyncOutboxEntry> = emptyList()
)

object LocalHealthVaultCodec {
    fun encode(snapshot: LocalHealthSnapshot): String {
        val p = snapshot.profile
        val profile = JSONObject()
            .put("user_id", p.userId).put("full_name", p.fullName).put("date_of_birth", p.dateOfBirth)
            .put("sex", p.sex).put("blood_type", p.bloodType).put("height_cm", p.heightCm)
            .put("weight_kg", p.weightKg).put("emergency_contact_name", p.emergencyContactName)
            .put("emergency_contact_phone", p.emergencyContactPhone).put("allergies", p.allergies)
            .put("conditions", p.conditions)
        val d = snapshot.dashboard
        val measurements = JSONObject()
        d.measurements.forEach { (key, m) -> measurements.put(key, JSONObject().put("value", m.value).put("unit", m.unit).put("measured_at", m.measuredAt).put("source", m.source)) }
        val history = JSONArray()
        d.measurementHistory.forEach { m -> history.put(JSONObject().put("metric", m.metric).put("value", m.value).put("unit", m.unit).put("measured_at", m.measuredAt).put("source", m.source)) }
        val dashboard = JSONObject().put("has_profile", d.hasProfile).put("full_name", d.fullName).put("blood_type", d.bloodType)
            .put("height_cm", d.heightCm ?: JSONObject.NULL).put("weight_kg", d.weightKg ?: JSONObject.NULL).put("bmi", d.bmi ?: JSONObject.NULL)
            .put("allergies", d.allergies).put("conditions", d.conditions).put("medical_record_count", d.medicalRecordCount)
            .put("latest_measurement_at", d.latestMeasurementAt).put("measurements", measurements).put("measurement_history", history)
        val records = JSONArray()
        snapshot.records.forEach { r -> records.put(JSONObject().put("id", r.id).put("title", r.title).put("record_type", r.recordType).put("facility", r.facility).put("clinician", r.clinician).put("date", r.date).put("summary", r.summary)) }
        val care = JSONObject()
        snapshot.careItems.forEach { (kind, items) -> care.put(kind, JSONArray().apply { items.forEach { item -> put(item.toJson()) } }) }
        val goalProgress = JSONObject()
        snapshot.goalProgress.forEach { (goalId, entries) ->
            goalProgress.put(goalId, JSONArray().apply { entries.forEach { entry ->
                put(JSONObject().put("id", entry.id).put("goal_id", entry.goalId).put("value", entry.value).put("unit", entry.unit)
                    .put("source", entry.source).put("note", entry.note).put("recorded_at", entry.recordedAt))
            } })
        }
        val attachments = JSONArray()
        snapshot.attachments.forEach { item ->
            attachments.put(JSONObject().put("id", item.id).put("file_name", item.fileName).put("mime_type", item.mimeType)
                .put("size_bytes", item.sizeBytes).put("created_at", item.createdAt).put("linked_record_id", item.linkedRecordId ?: JSONObject.NULL))
        }
        val journal = JSONArray()
        snapshot.journalEntries.forEach { entry -> journal.put(JSONObject().put("id", entry.id).put("category", entry.category).put("title", entry.title).put("note", entry.note).put("mood_score", entry.moodScore ?: JSONObject.NULL).put("energy_score", entry.energyScore ?: JSONObject.NULL).put("is_private", entry.isPrivate).put("occurred_at", entry.occurredAt).put("created_at", entry.createdAt)) }
        val syncOutbox = JSONArray()
        snapshot.syncOutbox.forEach { item ->
            syncOutbox.put(JSONObject().put("idempotency_key", item.idempotencyKey).put("scope", item.scope)
                .put("expected_revision", item.expectedRevision).put("encrypted_payload", item.encryptedPayload)
                .put("sha256", item.sha256).put("purpose", item.purpose).put("policy_version", item.policyVersion)
                .put("created_at", item.createdAt))
        }
        return JSONObject().put("version", 1).put("onboarding_complete", snapshot.onboardingComplete).put("profile", profile).put("dashboard", dashboard).put("records", records).put("care_items", care).put("journal_entries", journal).put("attachments", attachments).put("goal_progress", goalProgress).put("sync_outbox", syncOutbox).toString()
    }

    fun decode(raw: String): LocalHealthSnapshot {
        val root = JSONObject(raw)
        val p = root.optJSONObject("profile") ?: JSONObject()
        val profile = PatientProfile(p.optString("user_id", "local-device"), p.optString("full_name"), p.optString("date_of_birth"), p.optString("sex"), p.optString("blood_type"), p.optString("height_cm"), p.optString("weight_kg"), p.optString("emergency_contact_name"), p.optString("emergency_contact_phone"), p.optString("allergies"), p.optString("conditions"))
        val j = root.optJSONObject("dashboard") ?: JSONObject()
        val measures = j.optJSONObject("measurements") ?: JSONObject()
        val measurementMap = measures.keys().asSequence().associateWith { key ->
            val m = measures.getJSONObject(key); HealthMeasurement(m.optDouble("value"), m.optString("unit"), m.optString("measured_at"), m.optString("source"))
        }
        val historyArray = j.optJSONArray("measurement_history") ?: JSONArray()
        val history = (0 until historyArray.length()).map { i -> val m = historyArray.getJSONObject(i); HealthMeasurementPoint(m.optString("metric"), m.optDouble("value"), m.optString("unit"), m.optString("measured_at"), m.optString("source")) }
        val dashboard = HealthDashboard(j.optBoolean("has_profile"), j.optString("full_name"), j.optString("blood_type"), j.nullableDouble("height_cm"), j.nullableDouble("weight_kg"), j.nullableDouble("bmi"), j.optString("allergies"), j.optString("conditions"), j.optInt("medical_record_count"), j.optString("latest_measurement_at"), measurementMap, history)
        val recordsArray = root.optJSONArray("records") ?: JSONArray()
        val records = (0 until recordsArray.length()).map { i -> val r = recordsArray.getJSONObject(i); MedicalRecord(r.optString("id"), r.optString("title"), r.optString("record_type"), r.optString("facility"), r.optString("clinician"), r.optString("date"), r.optString("summary")) }
        val careJson = root.optJSONObject("care_items") ?: JSONObject()
        val careItems = careJson.keys().asSequence().associateWith { kind ->
            val items = careJson.optJSONArray(kind) ?: JSONArray()
            (0 until items.length()).map { i -> careItemFromJson(items.getJSONObject(i)) }
        }
        val journalArray = root.optJSONArray("journal_entries") ?: JSONArray()
        val journal = (0 until journalArray.length()).map { i -> journalArray.getJSONObject(i).let { entry -> JournalEntry(entry.optString("id"), entry.optString("category"), entry.optString("title"), entry.optString("note"), if (entry.has("mood_score") && !entry.isNull("mood_score")) entry.optInt("mood_score") else null, if (entry.has("energy_score") && !entry.isNull("energy_score")) entry.optInt("energy_score") else null, entry.optBoolean("is_private"), entry.optString("occurred_at"), entry.optString("created_at")) } }
        val goalProgressJson = root.optJSONObject("goal_progress") ?: JSONObject()
        val goalProgress = goalProgressJson.keys().asSequence().associateWith { goalId ->
            val entries = goalProgressJson.optJSONArray(goalId) ?: JSONArray()
            (0 until entries.length()).map { i ->
                val entry = entries.getJSONObject(i)
                GoalProgressEntry(entry.optString("id"), entry.optString("goal_id", goalId), entry.optDouble("value"), entry.optString("unit"),
                    entry.optString("source"), entry.optString("note"), entry.optString("recorded_at"))
            }
        }
        val attachmentArray = root.optJSONArray("attachments") ?: JSONArray()
        val attachments = (0 until attachmentArray.length()).map { i ->
            val item = attachmentArray.getJSONObject(i)
            LocalHealthAttachment(item.optString("id"), item.optString("file_name"), item.optString("mime_type", "application/octet-stream"),
                item.optLong("size_bytes"), item.optString("created_at"), if (item.has("linked_record_id") && !item.isNull("linked_record_id")) item.optString("linked_record_id") else null)
        }
        val outboxArray = root.optJSONArray("sync_outbox") ?: JSONArray()
        val syncOutbox = (0 until outboxArray.length()).map { i ->
            val item = outboxArray.getJSONObject(i)
            LocalSyncOutboxEntry(item.optString("idempotency_key"), item.optString("scope"), item.optLong("expected_revision"),
                item.optString("encrypted_payload"), item.optString("sha256"), item.optString("purpose"),
                item.optInt("policy_version"), item.optString("created_at"))
        }
        return LocalHealthSnapshot(profile, dashboard, records, root.optBoolean("onboarding_complete", false), careItems, journal, attachments, goalProgress, syncOutbox)
    }

    private fun CareItem.toJson() = JSONObject().put("id", id).put("title", title).put("status", status).put("created_at", createdAt)
        .put("starts_at", startsAt).put("due_at", dueAt).put("visit_type", visitType).put("provider_name", providerName)
        .put("provider_specialty", providerSpecialty).put("facility_name", facilityName).put("location", location).put("visit_mode", visitMode)
        .put("medication_name", medicationName).put("dose", dose).put("frequency", frequency).put("metric", metric).put("value", value)
        .put("unit", unit).put("source", source).put("notes", notes).put("goal_type", goalType).put("target_value", targetValue).put("current_value", currentValue)

    private fun careItemFromJson(j: JSONObject) = CareItem(j.optString("id"), j.optString("title"), j.optString("status", "active"), j.optString("created_at"), j.optString("starts_at"), j.optString("due_at"), j.optString("visit_type"), j.optString("provider_name"), j.optString("provider_specialty"), j.optString("facility_name"), j.optString("location"), j.optString("visit_mode"), j.optString("medication_name"), j.optString("dose"), j.optString("frequency"), j.optString("metric"), j.optDouble("value"), j.optString("unit"), j.optString("source"), j.optString("notes"), j.optString("goal_type"), j.optDouble("target_value"), j.optDouble("current_value"))

    private fun JSONObject.nullableDouble(key: String): Double? = if (!has(key) || isNull(key)) null else optDouble(key)
}

/** AES-256-GCM encrypted, app-private, atomic device storage backed by Android Keystore. */
class AndroidLocalHealthVault(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "health-vault.enc"))
    private val alias = "momken_health_vault_key_v1"

    @Synchronized fun read(): LocalHealthSnapshot {
        val encrypted = try {
            file.openRead().use { it.readBytes() }
        } catch (_: java.io.FileNotFoundException) {
            return LocalHealthSnapshot()
        }
        return runCatching {
            LocalHealthVaultCodec.decode(String(LocalHealthVaultCrypto.decrypt(encrypted, key()), StandardCharsets.UTF_8))
        }.getOrElse { throw IllegalStateException("تعذّر فتح الملف الصحي المحلي المحمي", it) }
    }

    @Synchronized fun write(snapshot: LocalHealthSnapshot) {
        val bytes = LocalHealthVaultCrypto.encrypt(LocalHealthVaultCodec.encode(snapshot).toByteArray(StandardCharsets.UTF_8), key())
        var stream: java.io.FileOutputStream? = null
        try {
            stream = file.startWrite()
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Throwable) {
            stream?.let(file::failWrite)
            throw error
        }
    }

    @Synchronized fun update(transform: (LocalHealthSnapshot) -> LocalHealthSnapshot) {
        write(transform(read()))
    }

    @Synchronized fun clear() {
        file.delete()
        runCatching { keyStore().deleteEntry(alias) }
    }

    private fun key(): SecretKey {
        val store = keyStore()
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
}


/** Installed once by the Android application; repositories use it instead of implicit API writes. */
object LocalHealthVaultRegistry {
    @Volatile var current: AndroidLocalHealthVault? = null
}
