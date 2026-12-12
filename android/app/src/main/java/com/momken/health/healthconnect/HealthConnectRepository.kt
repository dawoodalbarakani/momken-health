package com.momken.health.healthconnect

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.ZoneId

internal fun healthConnectLocalDate(now: Instant, zone: ZoneId) = now.atZone(zone).toLocalDate()

data class SleepSessionSummary(
    val start: Instant,
    val end: Instant,
    val recordId: String = "",
    val sourcePackage: String = "health_connect"
) {
    val durationMinutes: Long get() = sleepSessionDurationMinutes(start, end)
}

data class HealthConnectSnapshot(
    val stepsToday: Long? = null,
    val sleepSessions: List<SleepSessionSummary> = emptyList(),
    val refreshedAt: Instant = Instant.now(),
    val syncRecords: List<HealthConnectSyncRecord> = emptyList()
)

class HealthConnectRepository(private val client: HealthConnectClient) {
    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    suspend fun readSnapshot(granted: Set<String>, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()): HealthConnectSnapshot {
        val today = healthConnectLocalDate(now, zone)
        val todayStart = today.atStartOfDay(zone).toInstant()
        val weekStart = today.minusDays(7).atStartOfDay(zone).toInstant()
        val steps = if (READ_STEPS in granted) {
            val result = client.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(todayStart, now)))
            result[StepsRecord.COUNT_TOTAL] ?: 0L
        } else null
        val sleep = if (READ_SLEEP in granted) {
            val sessions = mutableListOf<SleepSessionSummary>()
            var pageToken: String? = null
            do {
                val response = client.readRecords(
                    ReadRecordsRequest(
                        recordType = SleepSessionRecord::class,
                        timeRangeFilter = TimeRangeFilter.between(weekStart, now),
                        pageSize = 100,
                        pageToken = pageToken
                    )
                )
                sessions += response.records.map { record ->
                    val origin = record.metadata.dataOrigin.packageName
                    val id = record.metadata.id.ifBlank { "sleep:${record.startTime}:${record.endTime}:$origin" }
                    SleepSessionSummary(record.startTime, record.endTime, id, origin)
                }
                pageToken = response.pageToken
            } while (!pageToken.isNullOrEmpty())
            sessions.filter { it.durationMinutes > 0 }.sortedByDescending { it.end }
        } else emptyList()
        val syncRecords = buildHealthConnectSyncRecords(steps, today.toString(), sleep, now)
        return HealthConnectSnapshot(steps, sleep, now, syncRecords)
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        val READ_STEPS: String = HealthPermission.getReadPermission(StepsRecord::class)
        val READ_SLEEP: String = HealthPermission.getReadPermission(SleepSessionRecord::class)
        val PERMISSIONS: Set<String> = setOf(READ_STEPS, READ_SLEEP)
    }
}
