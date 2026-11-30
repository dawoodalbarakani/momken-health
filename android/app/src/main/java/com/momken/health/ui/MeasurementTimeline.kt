package com.momken.health.ui

import java.time.Instant

data class TimelineMeasurement(
    val metric: String,
    val value: Double,
    val unit: String,
    val measuredAt: String,
    val source: String
)

fun trustedTimelineMeasurements(items: List<TimelineMeasurement>): List<TimelineMeasurement> {
    val trustedSources = setOf("clinical", "provider_verified", "device_verified")
    return items.filter { item ->
        item.metric.isNotBlank() && item.value.isFinite() && item.unit.isNotBlank() &&
            item.source.lowercase() in trustedSources &&
            runCatching { Instant.parse(item.measuredAt) }.isSuccess
    }.sortedByDescending { Instant.parse(it.measuredAt) }
}
