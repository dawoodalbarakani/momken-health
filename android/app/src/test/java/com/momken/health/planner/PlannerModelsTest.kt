package com.momken.health.planner

import com.momken.health.auth.CareItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerModelsTest {
    @Test fun `planner combines appointment and reminder dates in chronological order`() {
        val items = listOf(
            PlannerEntry.from("reminders", CareItem(id = "r1", title = "Water", dueAt = "2026-12-03T08:00:00Z")),
            PlannerEntry.from("appointments", CareItem(id = "a1", title = "Checkup", startsAt = "2026-12-02T09:00:00Z"))
        )
        assertEquals(listOf("a1", "r1"), sortPlannerEntries(items).map { it.id })
    }

    @Test fun `planner ignores entries without a usable date and cancelled entries`() {
        val items = listOf(
            PlannerEntry.from("appointments", CareItem(id = "no-date", title = "Unknown")),
            PlannerEntry.from("appointments", CareItem(id = "cancelled", title = "Cancelled", status = "cancelled", startsAt = "2026-12-02T09:00:00Z")),
            PlannerEntry.from("reminders", CareItem(id = "valid", title = "Reminder", dueAt = "2026-12-03T08:00:00Z"))
        )
        assertEquals(listOf("valid"), sortPlannerEntries(items).map { it.id })
    }

    @Test fun `planner labels source type without altering the original title`() {
        val entry = PlannerEntry.from("appointments", CareItem(id = "a1", title = "Visit", startsAt = "2026-12-02T09:00:00Z"))
        assertEquals("Visit", entry.title)
        assertEquals(PlannerKind.APPOINTMENT, entry.kind)
        assertTrue(entry.timestampMillis > 0)
    }

    @Test fun `week and month filters use calendar boundaries`() {
        val entries = listOf(
            PlannerEntry.from("appointments", CareItem(id = "before-week", title = "Before", startsAt = "2026-11-29T10:00:00Z")),
            PlannerEntry.from("appointments", CareItem(id = "in-week", title = "This week", startsAt = "2026-12-01T10:00:00Z")),
            PlannerEntry.from("reminders", CareItem(id = "in-month", title = "This month", dueAt = "2026-12-20T10:00:00Z")),
            PlannerEntry.from("reminders", CareItem(id = "next-month", title = "Next month", dueAt = "2027-01-02T10:00:00Z"))
        )
        val today = LocalDate.parse("2026-12-01")
        assertEquals(listOf("in-week"), filterPlannerEntries(entries, PlannerPeriod.WEEK, today).map { it.id })
        assertEquals(listOf("in-week", "in-month"), filterPlannerEntries(entries, PlannerPeriod.MONTH, today).map { it.id })
    }


    @Test fun `planner entries route to the matching management workflow`() {
        assertEquals("appointments", plannerFeatureRoute(PlannerKind.APPOINTMENT))
        assertEquals("reminders", plannerFeatureRoute(PlannerKind.REMINDER))
    }

}
