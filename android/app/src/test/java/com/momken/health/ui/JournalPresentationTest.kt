package com.momken.health.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPresentationTest {
    @Test fun moodEntryRequiresBothScoresInRange() {
        assertTrue(MoodEnergyDraft(4, 3, "").isValid())
        assertFalse(MoodEnergyDraft(0, 3, "").isValid())
        assertFalse(MoodEnergyDraft(4, 6, "").isValid())
    }

    @Test fun moodLabelsAreLocalizedAndDoNotDiagnose() {
        assertEquals("جيد", moodScoreLabel(4, "ar"))
        assertEquals("Good", moodScoreLabel(4, "en"))
        assertEquals("غير محدد", moodScoreLabel(0, "ar"))
    }

    @Test fun journalNotesAreTrimmedAndBounded() {
        assertTrue(MoodEnergyDraft(3, 3, "  يوم هادئ  ").normalizedNote() == "يوم هادئ")
        assertFalse(MoodEnergyDraft(3, 3, "x".repeat(2001)).isValid())
    }
}
