package com.momken.health.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalHealthScopeProjectionTest {
    private val source = LocalHealthSnapshot(
        profile = PatientProfile(userId = "local-device", fullName = "Patient", allergies = "Peanuts"),
        dashboard = HealthDashboard(
            hasProfile = true, fullName = "Patient", bloodType = "O+",
            heightCm = 170.0, weightKg = 70.0, bmi = 24.2,
            measurements = mapOf("weight_kg" to HealthMeasurement(70.0,"kg","2026-12-05T10:00:00Z")),
            measurementHistory = listOf(HealthMeasurementPoint("weight_kg",70.0,"kg","2026-12-05T10:00:00Z","manual"))
        ),
        records = listOf(MedicalRecord("record-1","Lab","lab","","","2026-12-05","Result")),
        careItems = mapOf(
            "medications" to listOf(CareItem(id="med-1",title="Medicine",medicationName="Medicine")),
            "appointments" to listOf(CareItem(id="appt-1",title="Visit")),
            "reminders" to listOf(CareItem(id="rem-1",title="Reminder")),
            "goals" to listOf(CareItem(id="goal-1",title="Walk",goalType="activity"))
        ),
        journalEntries = listOf(
            JournalEntry("public-1","personal","Note","Shareable",null,null,false,"2026-12-05T10:00:00Z","2026-12-05T10:00:00Z"),
            JournalEntry("private-1","personal","Private","Do not upload",null,null,true,"2026-12-05T10:00:00Z","2026-12-05T10:00:00Z")
        ),
        attachments = listOf(LocalHealthAttachment("123e4567-e89b-12d3-a456-426614174000","scan.pdf","application/pdf",4,"2026-12-05T10:00:00Z","record-1")),
        goalProgress = mapOf("goal-1" to listOf(GoalProgressEntry("progress-1","goal-1",2.0,"km","manual","","2026-12-05T10:00:00Z")))
    )

    @Test fun profileScopeExcludesMeasurementsRecordsAndCareItems() {
        val projected = LocalHealthScopeProjection.project(source, "profile")
        assertEquals("Patient", projected.profile.fullName)
        assertTrue(projected.records.isEmpty())
        assertTrue(projected.dashboard.measurements.isEmpty())
        assertTrue(projected.dashboard.measurementHistory.isEmpty())
        assertTrue(projected.careItems.isEmpty())
        assertTrue(projected.attachments.isEmpty())
    }

    @Test fun medicalRecordScopeIncludesOnlyRecordsAndTheirAttachments() {
        val projected = LocalHealthScopeProjection.project(source, "medical_records")
        assertEquals(listOf("record-1"), projected.records.map { it.id })
        assertEquals(listOf("123e4567-e89b-12d3-a456-426614174000"), projected.attachments.map { it.id })
        assertTrue(projected.careItems.isEmpty())
        assertTrue(projected.journalEntries.isEmpty())
    }

    @Test fun journalScopeNeverIncludesPrivateEntries() {
        val projected = LocalHealthScopeProjection.project(source, "journal")
        assertEquals(listOf("public-1"), projected.journalEntries.map { it.id })
        assertFalse(projected.journalEntries.any { it.isPrivate })
    }

    @Test fun carePlanScopeIncludesGoalsAndProgressOnly() {
        val projected = LocalHealthScopeProjection.project(source, "care_plans")
        assertEquals(listOf("goal-1"), projected.careItems["goals"]?.map { it.id })
        assertEquals(1, projected.goalProgress["goal-1"]?.size)
        assertTrue(projected.records.isEmpty())
        assertTrue(projected.journalEntries.isEmpty())
    }

    @Test fun unsupportedScopeIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalHealthScopeProjection.project(source, "all_data")
        }
    }
}

