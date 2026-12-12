package com.momken.health.auth

data class LocalHealthScopePreview(
    val scope: String,
    val itemCount: Int,
    val attachmentCount: Int = 0,
    val excludedPrivateJournalEntries: Int = 0,
    val details: List<String> = emptyList()
)

/** Projects one consent scope into an isolated snapshot; unrelated health categories are omitted. */
object LocalHealthScopeProjection {
    val SUPPORTED_SCOPES = setOf(
        "profile", "medical_records", "medications", "appointments",
        "measurements", "reminders", "care_plans", "journal"
    )

    fun project(source: LocalHealthSnapshot, scope: String): LocalHealthSnapshot {
        require(scope in SUPPORTED_SCOPES) { "Unsupported health sync scope" }
        val emptyProfile = PatientProfile(userId = "local-device")
        val emptyDashboard = HealthDashboard()
        return when (scope) {
            "profile" -> LocalHealthSnapshot(
                profile = source.profile,
                dashboard = source.dashboard.copy(
                    medicalRecordCount = 0,
                    latestMeasurementAt = "",
                    measurements = emptyMap(),
                    measurementHistory = emptyList()
                ),
                onboardingComplete = source.onboardingComplete
            )
            "medical_records" -> LocalHealthSnapshot(
                records = source.records,
                attachments = source.attachments
            )
            "medications" -> LocalHealthSnapshot(
                careItems = source.careItems["medications"]?.let { mapOf("medications" to it) } ?: emptyMap()
            )
            "appointments" -> LocalHealthSnapshot(
                careItems = source.careItems["appointments"]?.let { mapOf("appointments" to it) } ?: emptyMap()
            )
            "measurements" -> LocalHealthSnapshot(
                dashboard = emptyDashboard.copy(
                    heightCm = source.dashboard.heightCm,
                    weightKg = source.dashboard.weightKg,
                    bmi = source.dashboard.bmi,
                    latestMeasurementAt = source.dashboard.latestMeasurementAt,
                    measurements = source.dashboard.measurements,
                    measurementHistory = source.dashboard.measurementHistory
                ),
                careItems = source.careItems["measurements"]?.let { mapOf("measurements" to it) } ?: emptyMap()
            )
            "reminders" -> LocalHealthSnapshot(
                careItems = source.careItems["reminders"]?.let { mapOf("reminders" to it) } ?: emptyMap()
            )
            "care_plans" -> LocalHealthSnapshot(
                careItems = source.careItems["goals"]?.let { mapOf("goals" to it) } ?: emptyMap(),
                goalProgress = source.goalProgress
            )
            "journal" -> LocalHealthSnapshot(
                journalEntries = source.journalEntries.filterNot { it.isPrivate }
            )
            else -> LocalHealthSnapshot(profile = emptyProfile)
        }
    }

    fun preview(source: LocalHealthSnapshot, scope: String): LocalHealthScopePreview {
        val projected = project(source, scope)
        val count = projected.records.size +
            projected.careItems.values.sumOf { it.size } +
            projected.journalEntries.size +
            projected.dashboard.measurements.size +
            projected.dashboard.measurementHistory.size +
            projected.goalProgress.values.sumOf { it.size } +
            if (scope == "profile" && projected.profile.fullName.isNotBlank()) 1 else 0
        val details = when (scope) {
            "profile" -> listOf(
                "full_name: ${projected.profile.fullName}",
                "date_of_birth: ${projected.profile.dateOfBirth}",
                "sex: ${projected.profile.sex}",
                "blood_type: ${projected.profile.bloodType}",
                "height_cm: ${projected.profile.heightCm}",
                "weight_kg: ${projected.profile.weightKg}",
                "emergency_contact_name: ${projected.profile.emergencyContactName}",
                "emergency_contact_phone: ${projected.profile.emergencyContactPhone}",
                "allergies: ${projected.profile.allergies}",
                "conditions: ${projected.profile.conditions}"
            ).filter { it.substringAfter(": ").isNotBlank() }
            "medical_records" -> projected.records.map { "${it.date} · ${it.title} · ${it.recordType} · ${it.facility} · ${it.clinician} · ${it.summary}" } +
                projected.attachments.map { "Attachment: ${it.fileName} (${it.sizeBytes} bytes)" }
            "medications" -> projected.careItems["medications"].orEmpty().map { "${it.medicationName} · ${it.dose} · ${it.frequency} · ${it.status}" }
            "appointments" -> projected.careItems["appointments"].orEmpty().map { "${it.startsAt} · ${it.title} · ${it.providerName} · ${it.facilityName} · ${it.visitMode} · ${it.status}" }
            "measurements" -> projected.dashboard.measurements.map { (metric, value) -> "$metric · ${value.value} ${value.unit} · ${value.measuredAt} · ${value.source}" } +
                projected.dashboard.measurementHistory.map { "${it.metric} · ${it.value} ${it.unit} · ${it.measuredAt} · ${it.source}" } +
                projected.careItems["measurements"].orEmpty().map { "${it.metric} · ${it.value} ${it.unit} · ${it.createdAt}" }
            "reminders" -> projected.careItems["reminders"].orEmpty().map { "${it.title} · ${it.dueAt} · ${it.notes}" }
            "care_plans" -> projected.careItems["goals"].orEmpty().map { "${it.title} · ${it.goalType} · ${it.currentValue}/${it.targetValue} ${it.unit}" } +
                projected.goalProgress.values.flatten().map { "Progress: ${it.value} ${it.unit} · ${it.recordedAt} · ${it.note}" }
            "journal" -> projected.journalEntries.map { "${it.occurredAt} · ${it.category} · ${it.title} · ${it.note} · mood=${it.moodScore ?: "-"} · energy=${it.energyScore ?: "-"}" }
            else -> emptyList()
        }.filter { it.isNotBlank() }
        return LocalHealthScopePreview(
            scope = scope,
            itemCount = count,
            attachmentCount = projected.attachments.size,
            excludedPrivateJournalEntries = if (scope == "journal") source.journalEntries.count { it.isPrivate } else 0,
            details = details
        )
    }
}

