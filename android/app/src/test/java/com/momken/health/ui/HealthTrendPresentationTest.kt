package com.momken.health.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthTrendPresentationTest {
    @Test fun `normalizes readings in chronological order`() {
        assertEquals(listOf(0f, 0.5f, 1f), normalizedTrendValues(listOf(10.0, 15.0, 20.0)))
    }

    @Test fun `flat readings stay centered`() {
        assertEquals(listOf(0.5f, 0.5f, 0.5f), normalizedTrendValues(listOf(8.0, 8.0, 8.0)))
    }

    @Test fun `invalid and missing readings are ignored`() {
        assertEquals(listOf(0f, 1f), normalizedTrendValues(listOf(Double.NaN, 4.0, Double.POSITIVE_INFINITY, 9.0)))
    }

    @Test fun `empty and single readings remain safe`() {
        assertEquals(emptyList<Float>(), normalizedTrendValues(emptyList()))
        assertEquals(listOf(0.5f), normalizedTrendValues(listOf(42.0)))
    }
}
