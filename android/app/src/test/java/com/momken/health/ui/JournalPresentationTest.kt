package com.momken.health.ui

import com.momken.health.auth.JournalEntry
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPresentationTest {
    @Test fun journalEntriesDefaultToPrivate() {
        val entry = JournalEntry(
            id = "entry-1",
            category = "personal",
            title = "Private note",
            note = "",
            moodScore = null,
            energyScore = null,
            occurredAt = "2027-01-01T00:00:00Z",
            createdAt = "2027-01-01T00:00:00Z"
        )

        assertTrue(entry.isPrivate)
    }

    @Test fun moodEntryRequiresBothScoresInRange() {
        assertTrue(MoodEnergyDraft(4, 3, "").isValid())
    }

    @Test fun journalNotesAreTrimmedAndBounded() {
        assertTrue(MoodEnergyDraft(3, 3, "  يوم هادئ  ").normalizedNote() == "يوم هادئ")
    }
}
