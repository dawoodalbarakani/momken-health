package com.momken.health.features

import java.time.Instant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppointmentLifecyclePresentationTest {
    private val now = Instant.parse("2027-01-01T12:00:00Z")

    @Test fun outcomeIsHiddenBeforeScheduledEnd() {
        assertFalse(canRecordAppointmentOutcome("confirmed", "2027-01-01T12:30:00Z", now))
    }

    @Test fun outcomeIsAvailableAtScheduledEnd() {
        assertTrue(canRecordAppointmentOutcome("confirmed", "2027-01-01T12:00:00Z", now))
    }

    @Test fun outcomeIsAvailableAfterScheduledEndWithOffset() {
        assertTrue(canRecordAppointmentOutcome("confirmed", "2027-01-01T14:30:00+03:00", now))
    }

    @Test fun outcomeIsHiddenForTerminalOrUnconfirmedStates() {
        listOf("requested", "rejected", "cancelled", "completed", "no_show").forEach { status ->
            assertFalse("$status must not expose outcome actions", canRecordAppointmentOutcome(status, "2027-01-01T11:00:00Z", now))
        }
    }

    @Test fun outcomeIsHiddenForInvalidEndTime() {
        assertFalse(canRecordAppointmentOutcome("confirmed", "not-a-date", now))
    }
}
