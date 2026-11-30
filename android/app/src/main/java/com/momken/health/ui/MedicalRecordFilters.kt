package com.momken.health.ui

import com.momken.health.auth.MedicalRecord

fun filterMedicalRecords(records: List<MedicalRecord>, query: String, type: String): List<MedicalRecord> {
    val normalizedQuery = query.trim()
    return records.filter { record ->
        val typeMatches = type == "all" || record.recordType.equals(type, ignoreCase = true)
        val queryMatches = normalizedQuery.isBlank() || listOf(
            record.title, record.recordType, record.facility, record.clinician, record.date, record.summary
        ).any { it.contains(normalizedQuery, ignoreCase = true) }
        typeMatches && queryMatches
    }
}
