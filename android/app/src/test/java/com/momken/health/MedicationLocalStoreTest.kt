package com.momken.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MedicationLocalStoreTest {
    @Test fun reminderTimeSchedulesTodayWhenStillAhead() {
        val now = ZonedDateTime.of(2026, 12, 2, 8, 0, 0, 0, ZoneId.of("Asia/Aden"))
        assertEquals("2026-12-02T09:30+03:00", nextMedicationReminderIso("09:30", now))
    }
    @Test fun reminderTimeRollsToTomorrowWhenTimeHasPassed() {
        val now = ZonedDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneId.of("Asia/Aden"))
        assertEquals("2026-12-03T09:30+03:00", nextMedicationReminderIso("09:30", now))
    }
    @Test fun invalidReminderTimeIsRejected() {
        assertNull(nextMedicationReminderIso("25:90"))
        assertNull(nextMedicationReminderIso("9am"))
    }
}
