package com.momken.health.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class HealthConnectDateTest {
    @Test fun `health connect date uses the supplied timezone near midnight`() {
        val instant = Instant.parse("2026-12-01T21:30:00Z")
        assertEquals("2026-12-02", healthConnectLocalDate(instant, ZoneId.of("Asia/Aden")).toString())
        assertEquals("2026-12-01", healthConnectLocalDate(instant, ZoneId.of("UTC")).toString())
    }
}
