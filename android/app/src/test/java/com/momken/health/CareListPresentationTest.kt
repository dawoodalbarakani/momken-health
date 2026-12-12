package com.momken.health

import org.junit.Assert.assertEquals
import org.junit.Test

class CareListPresentationTest {
    @Test fun activeMedicationStatusesStayInCurrentList() {
        assertEquals(MedicationListBucket.CURRENT, medicationListBucket("active"))
        assertEquals(MedicationListBucket.CURRENT, medicationListBucket("ongoing"))
        assertEquals(MedicationListBucket.CURRENT, medicationListBucket(""))
    }

    @Test fun completedAndStoppedMedicationsMoveToPreviousList() {
        listOf("completed", "expired", "discontinued", "stopped", "cancelled", "canceled")
            .forEach { assertEquals(it, MedicationListBucket.PREVIOUS, medicationListBucket(it)) }
    }

    @Test fun careListDoesNotMisreportApiFailureAsEmpty() {
        assertEquals(CareListLoadState.ERROR, careListLoadState(false, true, 0))
    }

    @Test fun careListPrioritizesLoadingThenErrorThenEmptyAndContent() {
        assertEquals(CareListLoadState.LOADING, careListLoadState(true, true, 3))
        assertEquals(CareListLoadState.ERROR, careListLoadState(false, true, 3))
        assertEquals(CareListLoadState.EMPTY, careListLoadState(false, false, 0))
        assertEquals(CareListLoadState.CONTENT, careListLoadState(false, false, 1))
    }
}
