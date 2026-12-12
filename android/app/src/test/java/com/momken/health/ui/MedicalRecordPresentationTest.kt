package com.momken.health.ui

import com.momken.health.auth.MedicalRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class MedicalRecordPresentationTest {
    private val records = listOf(
        MedicalRecord("older", "Old visit", "visit", "", "", "2025-11-30", ""),
        MedicalRecord("newer", "Recent lab", "lab", "", "", "2026-11-02", ""),
        MedicalRecord("invalid", "Unknown date", "other", "", "", "not-a-date", ""),
        MedicalRecord("same-month", "Second lab", "lab", "", "", "2026-11-01", "")
    )
    @Test fun `records are sorted newest first while invalid dates remain last`() {
        assertEquals(listOf("newer", "same-month", "older", "invalid"), sortMedicalRecords(records).map { it.id })
    }
    @Test fun `month headings group records using calendar year and month`() {
        val groups = groupMedicalRecordsByMonth(sortMedicalRecords(records))
        assertEquals(listOf("2026-11", "2025-11", "unknown"), groups.map { it.key })
        assertEquals(listOf("newer", "same-month"), groups.first().records.map { it.id })
    }
    @Test fun `empty server archive stays empty unless demo preview is explicitly enabled`() {
        val result = medicalRecordArchivePresentation(emptyList(), records, previewEnabled = false)
        assertEquals(emptyList<MedicalRecord>(), result.records)
        assertEquals(false, result.isDemoPreview)
    }
    @Test fun `demo records are marked as preview and never as account records`() {
        val result = medicalRecordArchivePresentation(emptyList(), records, previewEnabled = true)
        assertEquals(records, result.records)
        assertEquals(true, result.isDemoPreview)
    }
    @Test fun `real account records always take precedence over demo preview`() {
        val result = medicalRecordArchivePresentation(listOf(records.first()), records, previewEnabled = true)
        assertEquals(listOf(records.first()), result.records)
        assertEquals(false, result.isDemoPreview)
    }
}
