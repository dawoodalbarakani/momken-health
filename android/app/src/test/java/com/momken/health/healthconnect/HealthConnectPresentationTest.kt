package com.momken.health.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class HealthConnectPresentationTest {
    @Test fun `sleep duration is calculated in whole minutes`() {
        assertEquals(90L, sleepSessionDurationMinutes(Instant.parse("2026-12-01T21:00:00Z"), Instant.parse("2026-12-01T22:30:59Z")))
    }

    @Test fun `invalid sleep intervals do not create negative durations`() {
        assertEquals(0L, sleepSessionDurationMinutes(Instant.parse("2026-12-02T01:00:00Z"), Instant.parse("2026-12-02T00:00:00Z")))
    }

    @Test fun `duration labels are localized`() {
        assertEquals("1 h 30 m", formatHealthDuration(90, "en"))
        assertEquals("1 س 30 د", formatHealthDuration(90, "ar"))
    }

    @Test fun `sync payload uses stable daily steps and source record ids for sleep`() {
        val records = buildHealthConnectSyncRecords(
            steps = 6500L,
            localDate = "2026-12-01",
            sleepSessions = listOf(
                SleepSessionSummary(Instant.parse("2026-11-30T22:00:00Z"), Instant.parse("2026-12-01T05:00:00Z"), "sleep-record-7", "com.example.tracker")
            )
        )
        assertEquals(listOf("steps:2026-12-01", "sleep-record-7"), records.map { it.recordId })
        assertEquals(listOf("steps", "sleep_duration"), records.map { it.metric })
        assertEquals(listOf("count", "minutes"), records.map { it.unit })
        assertEquals(420.0, records[1].value, 0.0)
        assertEquals("com.example.tracker", records[1].sourcePackage)
    }



}
