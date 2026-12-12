package com.momken.health

import android.content.Context
import android.net.Uri
import com.momken.health.auth.LocalAttachmentVaultRegistry
import java.time.LocalDate

object MedicationLocalStore {
    private const val PREFS = "momken-health-medication-local"
    fun savePhoto(context: Context, medicationId: String, source: Uri): String? = runCatching {
        val vault = LocalAttachmentVaultRegistry.current ?: error("Local attachment vault unavailable")
        vault.importDocument(source, "medication:$medicationId").id
    }.getOrNull()

    fun photoId(context: Context, medicationId: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("photo:$medicationId", null)

    fun photoBytes(context: Context, medicationId: String): ByteArray? = runCatching {
        val id = photoId(context, medicationId) ?: return null
        LocalAttachmentVaultRegistry.current?.readDocument(id)
    }.getOrNull()

    fun rememberPhoto(context: Context, medicationId: String, attachmentId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("photo:$medicationId", attachmentId).apply()
    }

    fun deletePhoto(context: Context, medicationId: String) {
        photoId(context, medicationId)?.let { id -> runCatching { LocalAttachmentVaultRegistry.current?.deleteDocument(id) } }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("photo:$medicationId").remove("taken:$medicationId").apply()
    }

    fun wasTaken(context: Context, medicationId: String): Boolean = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("taken:$medicationId", null) == LocalDate.now().toString()
    fun setTaken(context: Context, medicationId: String, taken: Boolean) { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("taken:$medicationId", if (taken) LocalDate.now().toString() else "").apply() }
}

fun nextMedicationReminderIso(time: String, now: java.time.ZonedDateTime = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Aden"))): String? = runCatching {
    val parts = time.split(":")
    require(parts.size == 2)
    val hour = parts[0].toInt(); val minute = parts[1].toInt()
    require(hour in 0..23 && minute in 0..59)
    var due = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
    if (!due.isAfter(now)) due = due.plusDays(1)
    due.toOffsetDateTime().toString()
}.getOrNull()
