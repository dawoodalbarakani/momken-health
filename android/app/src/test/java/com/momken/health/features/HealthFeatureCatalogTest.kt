package com.momken.health.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.momken.health.auth.CareItem

class HealthFeatureCatalogTest {
    @Test fun `catalog exposes the complete patient feature groups`() {
        val ids = healthFeatureCatalog.map { it.id }
        assertEquals(23, ids.distinct().size)
        assertTrue(ids.containsAll(listOf("appointments", "medications", "vaccinations", "labs", "imaging", "procedures", "activity", "sleep", "nutrition", "reminders", "care-plan", "consents", "vitals", "allergies", "conditions", "documents", "providers", "devices", "health-connect", "family", "insurance", "emergency", "health-goals")))
    }

    @Test fun `every catalog feature has bilingual labels and a non-empty explanation`() {
        healthFeatureCatalog.forEach {
            assertTrue(it.titleAr.isNotBlank())
            assertTrue(it.titleEn.isNotBlank())
            assertTrue(it.descriptionAr.isNotBlank())
            assertTrue(it.descriptionEn.isNotBlank())
        }
    }

    @Test fun `feature page title uses the selected service name in both languages`() {
        assertEquals("المواعيد الطبية", healthFeatureTitle("appointments", "ar"))
        assertEquals("Appointments", healthFeatureTitle("appointments", "en"))
        assertEquals("تفاصيل الخدمة", healthFeatureTitle("unknown-feature", "ar"))
    }

    @Test fun `demo entry trims whitespace and rejects incomplete values`() {
        assertEquals("Visit" to "Demo note", buildDemoEntry(" Visit ", " Demo note "))
        assertEquals(null, buildDemoEntry("  ", "Note"))
        assertEquals(null, buildDemoEntry("Visit", "  "))
    }

    @Test fun `appointment requires a date, time and visit type`() {
        assertEquals(false, AppointmentDraft("", "09:00", "Follow-up").isValid())
        val today = java.time.LocalDate.parse("2026-12-03")
        assertEquals(false, AppointmentDraft("2026-12-04", "", "follow-up").isValid(today))
        assertEquals(false, AppointmentDraft("2026-12-04", "09:00", "").isValid(today))
        assertEquals(false, AppointmentDraft("2026-12-04", "25:90", "follow-up").isValid(today))
        assertEquals(true, AppointmentDraft("2026-12-04", "09:00", "follow-up").isValid(today))
        assertEquals(false, AppointmentDraft("2026-02-30", "09:00", "follow-up").isValid(java.time.LocalDate.parse("2026-02-01")))
        assertEquals(false, AppointmentDraft("2026-12-02", "09:00", "follow-up").isValid(java.time.LocalDate.parse("2026-12-03")))
    }

    @Test fun `appointments are grouped by lifecycle and local schedule`() {
        val now = java.time.Instant.parse("2026-12-03T10:00:00Z")
        assertEquals(AppointmentBucket.UPCOMING, appointmentBucket("active", "2026-12-03T11:00:00Z", now))
        assertEquals(AppointmentBucket.PAST, appointmentBucket("active", "2026-12-03T09:00:00Z", now))
        assertEquals(AppointmentBucket.CANCELLED, appointmentBucket("cancelled", "2026-12-03T11:00:00Z", now))
        assertEquals(AppointmentBucket.PAST, appointmentBucket("completed", "2026-12-04T11:00:00Z", now))
        assertEquals(AppointmentBucket.UPCOMING, appointmentBucket("active", "invalid", now))
    }

    @Test fun `upcoming appointments sort soonest first while past visits sort newest first`() {
        val now = java.time.Instant.parse("2026-12-03T10:00:00Z")
        val rows = listOf(
            CareItem(id = "later", title = "Later", startsAt = "2026-12-05T10:00:00Z"),
            CareItem(id = "old", title = "Old", startsAt = "2026-11-20T10:00:00Z"),
            CareItem(id = "soon", title = "Soon", startsAt = "2026-12-03T11:00:00Z"),
            CareItem(id = "recent", title = "Recent", startsAt = "2026-12-02T10:00:00Z"),
            CareItem(id = "cancelled", title = "Cancelled", status = "cancelled", startsAt = "2026-12-04T10:00:00Z")
        )
        assertEquals(listOf("soon", "later"), filterAppointments(rows, AppointmentBucket.UPCOMING, now).map { it.id })
        assertEquals(listOf("recent", "old"), filterAppointments(rows, AppointmentBucket.PAST, now).map { it.id })
        assertEquals(listOf("cancelled"), filterAppointments(rows, AppointmentBucket.CANCELLED, now).map { it.id })
    }

    @Test fun `medication requires name, dose and frequency`() {
        assertEquals(false, MedicationDraft("", "1 tablet", "Daily").isValid())
        assertEquals(false, MedicationDraft("Example", "", "Daily").isValid())
        assertEquals(false, MedicationDraft("Example", "1 tablet", "").isValid())
        assertEquals(true, MedicationDraft("Example", "1 tablet", "Daily").isValid())
    }

}
