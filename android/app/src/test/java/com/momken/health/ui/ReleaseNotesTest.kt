package com.momken.health.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    @Test fun `new install shows release notes`() {
        assertTrue(shouldShowWhatsNew(lastSeenVersion = null, currentVersion = "0.2.0"))
    }

    @Test fun `same version does not show release notes again`() {
        assertFalse(shouldShowWhatsNew(lastSeenVersion = "0.2.0", currentVersion = "0.2.0"))
    }

    @Test fun `new version shows release notes`() {
        assertTrue(shouldShowWhatsNew(lastSeenVersion = "0.1.0", currentVersion = "0.2.0"))
    }
}
