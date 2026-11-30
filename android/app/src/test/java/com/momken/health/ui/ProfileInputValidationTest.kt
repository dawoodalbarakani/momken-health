package com.momken.health.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileInputValidationTest {
    @Test fun `accepts blank optional date`() { assertTrue(isValidOptionalIsoDate("")) }
    @Test fun `accepts ISO date shape`() { assertTrue(isValidOptionalIsoDate("1990-04-25")) }
    @Test fun `rejects localized or incomplete date`() {
        assertFalse(isValidOptionalIsoDate("25/04/1990"))
        assertFalse(isValidOptionalIsoDate("1990-4-25"))
        assertFalse(isValidOptionalIsoDate("1990-04"))
    }
}
