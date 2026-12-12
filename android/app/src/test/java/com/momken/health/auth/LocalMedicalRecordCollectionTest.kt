package com.momken.health.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalMedicalRecordCollectionTest {
    private val original = MedicalRecord("r1", "CBC", "lab", "Clinic", "Doctor", "2026-12-05", "Summary")

    @Test fun addingRecordAppendsToLocalCollection() {
        val second = original.copy(id = "r2", title = "X-ray")
        assertEquals(listOf(original, second), LocalMedicalRecordCollection.add(listOf(original), second))
    }

    @Test fun addingDuplicateIdIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalMedicalRecordCollection.add(listOf(original), original)
        }
    }

    @Test fun updatingRecordReplacesOnlyMatchingLocalEntry() {
        val updated = original.copy(title = "Updated CBC")
        assertEquals(listOf(updated), LocalMedicalRecordCollection.update(listOf(original), updated))
    }

    @Test fun updatingMissingRecordIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            LocalMedicalRecordCollection.update(emptyList(), original)
        }
    }

    @Test fun deletingRecordRemovesItWithoutACloudCall() {
        assertEquals(emptyList<MedicalRecord>(), LocalMedicalRecordCollection.delete(listOf(original), original.id))
    }
}
