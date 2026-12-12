package com.momken.health.ui

import com.momken.health.auth.MedicalRecord
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicalRecordPdfContentTest {
    @Test fun `pdf content contains every source field and a clear demo disclaimer`() {
        val record = MedicalRecord(
            "demo-visit-1", "استشارة طب الأسرة", "visit", "مركز صنعاء الطبي",
            "د. سارة العريقي", "2026-11-28", "زيارة متابعة تجريبية"
        )
        val content = medicalRecordPdfContent(record, "ar")
        val allText = listOf(content.title, content.typeLabel, content.facility, content.clinician, content.date, content.summary, content.disclaimer).joinToString(" ")
        listOf("استشارة طب الأسرة", "زيارة", "مركز صنعاء الطبي", "د. سارة العريقي", "2026-11-28", "زيارة متابعة تجريبية", "توضيحية").forEach {
            assertTrue("Missing PDF content: $it", allText.contains(it))
        }
    }

    @Test fun `pdf content localizes labels and preserves unknown record types`() {
        val record = MedicalRecord("x", "Custom record", "custom", "", "", "2026-01-01", "Summary")
        val content = medicalRecordPdfContent(record, "en")
        assertTrue(content.typeLabel.contains("Medical record"))
        assertTrue(content.disclaimer.contains("Illustrative"))
        assertTrue(content.title == "Custom record")
    }
}
