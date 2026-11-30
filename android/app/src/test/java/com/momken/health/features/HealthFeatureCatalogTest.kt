package com.momken.health.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthFeatureCatalogTest {
    @Test fun `catalog exposes the complete patient feature groups`() {
        val ids = healthFeatureCatalog.map { it.id }
        assertEquals(22, ids.distinct().size)
        assertTrue(ids.containsAll(listOf("appointments", "medications", "vaccinations", "labs", "imaging", "procedures", "activity", "sleep", "nutrition", "reminders", "care-plan", "consents", "vitals", "allergies", "conditions", "documents", "providers", "devices", "family", "insurance", "emergency", "health-goals")))
    }

    @Test fun `every catalog feature has bilingual labels and a non-empty explanation`() {
        healthFeatureCatalog.forEach {
            assertTrue(it.titleAr.isNotBlank())
            assertTrue(it.titleEn.isNotBlank())
            assertTrue(it.descriptionAr.isNotBlank())
            assertTrue(it.descriptionEn.isNotBlank())
        }
    }

    @Test fun `demo entry trims whitespace and rejects incomplete values`() {
        assertEquals("Visit" to "Demo note", buildDemoEntry(" Visit ", " Demo note "))
        assertEquals(null, buildDemoEntry("  ", "Note"))
        assertEquals(null, buildDemoEntry("Visit", "  "))
    }

    @Test fun `appointment requires a date, time and visit type`() {
        assertEquals(false, AppointmentDraft("", "09:00", "Follow-up").isValid())
        assertEquals(false, AppointmentDraft("2026-12-01", "", "Follow-up").isValid())
        assertEquals(false, AppointmentDraft("2026-12-01", "09:00", "").isValid())
        assertEquals(true, AppointmentDraft("2026-12-01", "09:00", "Follow-up").isValid())
    }

    @Test fun `medication requires name, dose and frequency`() {
        assertEquals(false, MedicationDraft("", "1 tablet", "Daily").isValid())
        assertEquals(false, MedicationDraft("Example", "", "Daily").isValid())
        assertEquals(false, MedicationDraft("Example", "1 tablet", "").isValid())
        assertEquals(true, MedicationDraft("Example", "1 tablet", "Daily").isValid())
    }

}
