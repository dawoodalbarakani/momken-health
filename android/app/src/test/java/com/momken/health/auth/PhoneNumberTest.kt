package com.momken.health.auth

import org.junit.Assert.*
import org.junit.Test

class PhoneNumberTest {
    @Test fun convertsYemenNationalNumberToE164() {
        assertEquals("+967771234567", PhoneNumber.toE164("0771234567"))
    }
    @Test fun preservesAlreadyInternationalNumber() {
        assertEquals("+967771234567", PhoneNumber.toE164("+967 771 234 567"))
    }
    @Test fun convertsInternationalDigitsWithoutPlus() {
        assertEquals("+967771234567", PhoneNumber.toE164("967771234567"))
    }
    @Test fun normalizesArabicIndicDigits() {
        assertEquals("+967771234567", PhoneNumber.toE164("٠٧٧١٢٣٤٥٦٧"))
        assertTrue(PhoneNumber.isValidOtp("٢٤٦٨١٠"))
    }
    @Test fun rejectsMalformedPhoneNumber() {
        assertNull(PhoneNumber.toE164("123"))
    }
    @Test fun acceptsExactlySixDigitOtp() {
        assertTrue(PhoneNumber.isValidOtp("246810"))
        assertFalse(PhoneNumber.isValidOtp("24681"))
        assertFalse(PhoneNumber.isValidOtp("2468107"))
        assertFalse(PhoneNumber.isValidOtp("24A810"))
    }
}
