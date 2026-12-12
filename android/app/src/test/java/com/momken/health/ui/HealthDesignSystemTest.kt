package com.momken.health.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class HealthDesignSystemTest {
    @Test fun lightThemeUsesWhiteForAllCardContainerRoles() {
        val scheme = momkenHealthLightColorScheme()
        assertEquals(Color.White, scheme.surface)
        assertEquals(Color.White, scheme.surfaceVariant)
        assertEquals(Color.White, scheme.primaryContainer)
        assertEquals(Color.White, scheme.secondaryContainer)
        assertEquals(Color.White, scheme.tertiaryContainer)
        assertEquals(Color.White, scheme.errorContainer)
        assertEquals(Color.White, scheme.surface)
    }

    @Test fun darkThemeUsesDarkNeutralSurfacesInsteadOfLightCardColors() {
        val scheme = momkenHealthDarkColorScheme()
        assertEquals(Color(0xFF000000), scheme.background)
        assertEquals(Color(0xFF1C1C1E), scheme.surface)
        assertEquals(Color(0xFF2C2C2E), scheme.surfaceVariant)
        assertEquals(scheme.surfaceVariant, scheme.primaryContainer)
        assertEquals(scheme.surfaceVariant, scheme.secondaryContainer)
        assertEquals(scheme.surfaceVariant, scheme.tertiaryContainer)
        assertEquals(scheme.surfaceVariant, scheme.errorContainer)
    }
}
