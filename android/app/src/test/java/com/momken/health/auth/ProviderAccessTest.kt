package com.momken.health.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderAccessTest {
    @Test fun patientHealthDataIsSkippedForClinicianOnlyAccounts() {
        assertFalse(shouldLoadPatientHealthData(listOf("clinician"), rolesLoaded = true))
        assertTrue(shouldLoadPatientHealthData(listOf("patient", "clinician"), rolesLoaded = true))
        assertTrue(shouldLoadPatientHealthData(emptyList(), rolesLoaded = false))
    }

    @Test fun onlyClinicianAndProviderAdminCanManageProviderAppointments() {
        assertTrue(canManageProviderAppointments(listOf("clinician")))
        assertTrue(canManageProviderAppointments(listOf("patient", "provider_admin")))
        assertFalse(canManageProviderAppointments(listOf("patient")))
        assertFalse(canManageProviderAppointments(emptyList()))
    }
}
