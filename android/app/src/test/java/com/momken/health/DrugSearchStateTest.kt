package com.momken.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrugSearchStateTest {
    @Test fun medicationAutocompleteStartsAfterThreeCharacters() {
        assertFalse(shouldSearchMedicationCatalog(""))
        assertFalse(shouldSearchMedicationCatalog("am"))
        assertFalse(shouldSearchMedicationCatalog("  ab  "))
        assertTrue(shouldSearchMedicationCatalog("amo"))
        assertTrue(shouldSearchMedicationCatalog("  aspirin  "))
    }

    @Test fun newerSearchInvalidatesOlderInFlightRequest() {
        val gate = DrugSearchRequestGate()
        val older = gate.begin()
        val newer = gate.begin()

        assertFalse(gate.isCurrent(older))
        assertTrue(gate.isCurrent(newer))
    }

    @Test fun editingSearchInputInvalidatesInFlightRequest() {
        val gate = DrugSearchRequestGate()
        val request = gate.begin()

        gate.invalidate()

        assertFalse(gate.isCurrent(request))
    }





    @Test fun emptySearchDoesNotShowNoResultsBeforeARequest() {
        assertEquals(DrugSearchState.IDLE, drugSearchState(false, false, 0, false))
    }

    @Test fun successfulSearchWithNoMatchesShowsEmptyState() {
        assertEquals(DrugSearchState.EMPTY, drugSearchState(false, false, 0, true))
    }

    @Test fun matchingProductsShowResults() {
        assertEquals(DrugSearchState.RESULTS, drugSearchState(false, false, 2, true))
    }

    @Test fun loadingAndErrorTakePrecedence() {
        assertEquals(DrugSearchState.LOADING, drugSearchState(true, true, 2, true))
        assertEquals(DrugSearchState.ERROR, drugSearchState(false, true, 0, true))
    }

    @Test fun barcodeInputKeepsOnlyDigitsAndLimitsToFourteen() {
        assertEquals("01234567890123", normalizeDrugBarcode("01-2345 6789/012345"))
        assertEquals("", normalizeDrugBarcode("ABC-xyz"))
    }

    @Test fun barcodeInputConvertsArabicAndPersianDigitsToAscii() {
        assertEquals("4006381333931", normalizeDrugBarcode("٤٠٠٦٣٨١٣٣٣٩٣١"))
        assertEquals("036000291452", normalizeDrugBarcode("۰۳۶۰۰۰۲۹۱۴۵۲"))
    }

    @Test fun onlyStandardGtinLengthsAreAccepted() {
        assertTrue(isValidDrugBarcode("96385074"))
        assertTrue(isValidDrugBarcode("036000291452"))
        assertTrue(isValidDrugBarcode("4006381333931"))
        assertTrue(isValidDrugBarcode("10012345000017"))
        assertFalse(isValidDrugBarcode("1234567"))
        assertFalse(isValidDrugBarcode("123456789"))
        assertFalse(isValidDrugBarcode("12345678901"))
        assertFalse(isValidDrugBarcode("123456789012345"))
    }

    @Test fun barcodeCheckDigitMustMatchGtinChecksum() {
        assertFalse(isValidDrugBarcode("4006381333932"))
        assertFalse(isValidDrugBarcode("036000291453"))
        assertFalse(isValidDrugBarcode("96385075"))
    }
}
