package com.momken.health.healthconnect

import java.time.Duration
import java.time.Instant

 data class HealthConnectSyncRecord(
    val recordId: String,
    val metric: String,
    val value: Double,
    val unit: String,
    val recordedAt: Instant,
    val sourcePackage: String
)

fun buildHealthConnectSyncRecords(
    steps: Long?,
    localDate: String,
    sleepSessions: List<SleepSessionSummary>,
    recordedAt: Instant = Instant.now()
): List<HealthConnectSyncRecord> = buildList {
    if (steps != null && steps > 0) add(
        HealthConnectSyncRecord("steps:$localDate", "steps", steps.toDouble(), "count", recordedAt, "health_connect_aggregate")
    )
    sleepSessions.filter { it.durationMinutes > 0 && it.recordId.isNotBlank() }.forEach { session ->
        add(HealthConnectSyncRecord(session.recordId, "sleep_duration", session.durationMinutes.toDouble(), "minutes", session.end, session.sourcePackage))
    }
}

fun sleepSessionDurationMinutes(start: Instant, end: Instant): Long =
    Duration.between(start, end).toMinutes().coerceAtLeast(0)

fun formatHealthDuration(totalMinutes: Long, language: String): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val hours = safe / 60
    val minutes = safe % 60
    return if (language == "ar") {
        when {
            hours == 0L -> "$minutes د"
            minutes == 0L -> "$hours س"
            else -> "$hours س $minutes د"
        }
    } else {
        when {
            hours == 0L -> "$minutes m"
            minutes == 0L -> "$hours h"
            else -> "$hours h $minutes m"
        }
    }
}
