package com.momken.health.ui

import com.momken.health.auth.MedicalRecord
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MedicalRecordMonthGroup(val key: String, val records: List<MedicalRecord>)
data class MedicalRecordArchivePresentation(val records: List<MedicalRecord>, val isDemoPreview: Boolean)

fun medicalRecordArchivePresentation(
    accountRecords: List<MedicalRecord>,
    demoRecords: List<MedicalRecord>,
    previewEnabled: Boolean
): MedicalRecordArchivePresentation = when {
    accountRecords.isNotEmpty() -> MedicalRecordArchivePresentation(accountRecords, false)
    previewEnabled -> MedicalRecordArchivePresentation(demoRecords, true)
    else -> MedicalRecordArchivePresentation(emptyList(), false)
}

fun sortMedicalRecords(records: List<MedicalRecord>): List<MedicalRecord> = records.sortedWith(
    compareByDescending<MedicalRecord> { runCatching { LocalDate.parse(it.date) }.getOrNull() != null }
        .thenByDescending { runCatching { LocalDate.parse(it.date) }.getOrNull() }
        .thenBy { it.title.lowercase(Locale.ROOT) }
)

fun groupMedicalRecordsByMonth(records: List<MedicalRecord>): List<MedicalRecordMonthGroup> {
    val groups = linkedMapOf<String, MutableList<MedicalRecord>>()
    sortMedicalRecords(records).forEach { record ->
        val key = runCatching { YearMonth.from(LocalDate.parse(record.date)).toString() }.getOrDefault("unknown")
        groups.getOrPut(key) { mutableListOf() }.add(record)
    }
    return groups.map { (key, values) -> MedicalRecordMonthGroup(key, values.toList()) }
}

fun medicalRecordMonthLabel(key: String, language: String): String {
    if (key == "unknown") return if (language == "ar") "تاريخ غير محدد" else "Unknown date"
    val locale = if (language == "ar") Locale.forLanguageTag("ar") else Locale.ENGLISH
    return runCatching { YearMonth.parse(key).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale)) }.getOrDefault(key)
}
