package com.momken.health.ui

import com.momken.health.auth.GoalProgressEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class GoalProgressPresentationTest {
    @Test fun `goal progress is ordered by recorded timestamp oldest first`() {
        val entries=listOf(
            GoalProgressEntry("b","g",20.0,"minutes","manual","","2026-12-02T10:00:00Z"),
            GoalProgressEntry("a","g",10.0,"minutes","manual","","2026-12-01T10:00:00Z")
        )
        assertEquals(listOf("a","b"),sortGoalProgressEntries(entries).map { it.id })
    }
    @Test fun `unparseable timestamps sort after valid entries`() {
        val entries=listOf(GoalProgressEntry("bad","g",5.0,"minutes","manual","","invalid"),GoalProgressEntry("ok","g",4.0,"minutes","manual","","2026-12-01T10:00:00Z"))
        assertEquals(listOf("ok","bad"),sortGoalProgressEntries(entries).map { it.id })
    }
}
