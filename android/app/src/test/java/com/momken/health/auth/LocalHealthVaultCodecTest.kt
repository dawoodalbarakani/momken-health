package com.momken.health.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class LocalHealthVaultCodecTest {
    @Test fun `round trips complete patient profile without losing fields`() {
        val snapshot = LocalHealthSnapshot(
            profile = PatientProfile(
                userId = "local-device", fullName = "مستخدم تجريبي", dateOfBirth = "1990-04-03",
                sex = "male", bloodType = "O+", heightCm = "175", weightKg = "72",
                emergencyContactName = "جهة اتصال", emergencyContactPhone = "+967700000000",
                allergies = "pollen", conditions = "asthma"
            )
        )
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(snapshot))
        assertEquals(snapshot.profile, decoded.profile)
    }

    @Test fun `round trips clinical records and measurement provenance`() {
        val snapshot = LocalHealthSnapshot(
            dashboard = HealthDashboard(
                hasProfile = true, fullName = "Local", bloodType = "A+", heightCm = 170.0,
                weightKg = 65.0, bmi = 22.5, medicalRecordCount = 1,
                measurements = mapOf("heart_rate_bpm" to HealthMeasurement(72.0, "bpm", "2026-12-05T10:00:00Z", "manual")),
                measurementHistory = listOf(HealthMeasurementPoint("heart_rate_bpm", 72.0, "bpm", "2026-12-05T10:00:00Z", "manual"))
            ),
            records = listOf(MedicalRecord("r1", "Lab", "laboratory", "Local clinic", "Clinician", "2026-12-05", "Summary"))
        )
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(snapshot))
        assertEquals(snapshot.dashboard, decoded.dashboard)
        assertEquals(snapshot.records, decoded.records)
    }

    @Test fun `round trips locally owned care collections`() {
        val snapshot = LocalHealthSnapshot(careItems = mapOf(
            "medications" to listOf(CareItem(id = "m1", title = "Medication", medicationName = "Example", dose = "1 tablet", frequency = "daily", notes = "user entered")),
            "appointments" to listOf(CareItem(id = "a1", title = "Clinic visit", startsAt = "2026-12-06T09:00:00+03:00", status = "planned"))
        ))
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(snapshot))
        assertEquals(snapshot.careItems, decoded.careItems)
    }

    @Test fun `round trips private journal entries on device`() {
        val snapshot = LocalHealthSnapshot(journalEntries = listOf(JournalEntry("j1", "personal", "Private note", "Sensitive note", null, null, true, "2026-12-05T10:00:00Z", "2026-12-05T10:00:00Z")))
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(snapshot))
        assertEquals(snapshot.journalEntries, decoded.journalEntries)
    }

    @Test fun `empty vault has a safe default snapshot`() {
        val decoded = LocalHealthVaultCodec.decode("{}")
        assertNotNull(decoded)
        assertEquals(PatientProfile(userId = "local-device"), decoded.profile)
        assertEquals(emptyList<MedicalRecord>(), decoded.records)
    }
    @Test fun roundTripsAttachmentMetadataAndRecordLinks() {
        val attachment = LocalHealthAttachment("123e4567-e89b-12d3-a456-426614174000", "scan.pdf", "application/pdf", 2048, "2026-12-05T10:00:00Z", "r1")
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(LocalHealthSnapshot(attachments = listOf(attachment))))
        assertEquals(listOf(attachment), decoded.attachments)
    }

    @Test fun roundTripsGoalProgressHistoryLocally() {
        val entry = GoalProgressEntry("p1", "g1", 12.0, "minutes", "manual", "walk", "2026-12-05T10:00:00Z")
        val decoded = LocalHealthVaultCodec.decode(LocalHealthVaultCodec.encode(LocalHealthSnapshot(goalProgress = mapOf("g1" to listOf(entry)))))
        assertEquals(listOf(entry), decoded.goalProgress["g1"])
    }

    @Test fun roundTripsEncryptedSyncOutboxWithoutPersistingPassphrases() {
        val item = LocalSyncOutboxEntry(
            idempotencyKey = "123e4567-e89b-12d3-a456-426614174000",
            scope = "profile",
            expectedRevision = 3,
            encryptedPayload = "{\\\"ciphertext\\\":\\\"opaque\\\"}",
            sha256 = "a".repeat(64),
            purpose = "Personal backup",
            policyVersion = 2,
            createdAt = "2026-12-05T10:00:00Z"
        )
        val decoded = LocalHealthVaultCodec.decode(
            LocalHealthVaultCodec.encode(LocalHealthSnapshot(syncOutbox = listOf(item)))
        )
        assertEquals(listOf(item), decoded.syncOutbox)
    }

}
