package com.momken.health.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthPaletteTest {
    @Test
    fun lightThemeUsesAppleHealthRoseAccentAndSystemCanvas() {
        val scheme = momkenHealthLightColorScheme()
        assertEquals(HealthTokens.Rose, scheme.primary)
        assertEquals(HealthTokens.Canvas, scheme.background)
        assertEquals(HealthTokens.Surface, scheme.surface)
    }

    @Test
    fun darkThemeKeepsRoseAccent() {
        assertEquals(HealthTokens.RoseBright, momkenHealthDarkColorScheme().primary)
    }
}
