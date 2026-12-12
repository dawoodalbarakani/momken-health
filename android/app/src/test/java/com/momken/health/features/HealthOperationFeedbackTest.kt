package com.momken.health.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthOperationFeedbackTest {
    @Test fun keepsSuccessfulOperationMessageAndStatus() {
        val result = healthOperationFeedback(true, "تم حفظ الموعد", "ar")
        assertTrue(result.success)
        assertEquals("تم حفظ الموعد", result.message)
    }
    @Test fun keepsFailureMessageAndStatus() {
        val result = healthOperationFeedback(false, "Network unavailable", "en")
        assertFalse(result.success)
        assertEquals("Network unavailable", result.message)
    }
    @Test fun suppliesLocalizedFallbackWhenMessageIsBlank() {
        assertEquals("تمت العملية بنجاح.", healthOperationFeedback(true, "  ", "ar").message)
        assertEquals("The operation could not be completed. Please try again.", healthOperationFeedback(false, "", "en").message)
    }
}
