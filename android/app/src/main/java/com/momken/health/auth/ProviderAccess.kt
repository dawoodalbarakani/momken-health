package com.momken.health.auth

fun canManageProviderAppointments(roles: List<String>): Boolean =
    roles.any { it == "clinician" || it == "provider_admin" }

fun shouldLoadPatientHealthData(roles: List<String>, rolesLoaded: Boolean): Boolean =
    !rolesLoaded || "patient" in roles
