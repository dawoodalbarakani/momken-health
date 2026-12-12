package com.momken.health.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PatientActivityEvent(val id:String,val type:String,val entity:String,val summaryAr:String,val summaryEn:String,val occurredAt:String)

/** Activity timeline is derived only from device-local records; it never queries the API. */
class ActivityRepository {
    suspend fun list(token:String):List<PatientActivityEvent> = withContext(Dispatchers.IO) {
        val snapshot = LocalHealthVaultRegistry.current?.read() ?: error("التخزين الصحي المحلي غير مهيأ")
        val care = snapshot.careItems.flatMap { (kind, items) -> items.map { item ->
            PatientActivityEvent(item.id, "record_saved", kind, "تم حفظ ${item.title}", "Saved ${item.title}", item.createdAt)
        } }
        val journal = snapshot.journalEntries.map { entry ->
            val title = if (entry.isPrivate) "ملاحظة خاصة" else entry.title
            val titleEn = if (entry.isPrivate) "Private note" else entry.title
            PatientActivityEvent(entry.id, "journal_saved", "journal", "تمت إضافة $title", "Added $titleEn", entry.createdAt)
        }
        (care + journal).sortedByDescending { it.occurredAt }
    }
}
