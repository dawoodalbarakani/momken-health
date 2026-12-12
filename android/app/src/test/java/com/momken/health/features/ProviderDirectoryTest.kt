package com.momken.health.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderDirectoryTest {
    @Test fun directoryProvidesClearlyDemoOnlyProviderProfiles() {
        assertEquals(4, demoProviders.size)
        assertTrue(demoProviders.all { it.workplaceAr.contains("نموذجية") || it.workplaceEn.startsWith("Demo") })
    }
    @Test fun filtersProvidersByArabicOrEnglishNameAndSpecialty() {
        assertEquals("p2", filterDemoProviders("القلب", "ar").single().id)
        assertEquals("p3", filterDemoProviders("Pediatrics", "en").single().id)
    }
    @Test fun blankSearchReturnsAllProviders() {
        assertEquals(demoProviders, filterDemoProviders("   ", "en"))
    }
}
