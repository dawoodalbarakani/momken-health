package com.momken.health.planner

import com.momken.health.auth.CareItem
import java.time.Instant
import java.time.OffsetDateTime
import java.time.LocalDate
import java.time.ZoneId

enum class PlannerKind { APPOINTMENT, REMINDER }
enum class PlannerPeriod { TODAY, WEEK, MONTH, UPCOMING, ALL }

data class PlannerEntry(
    val id: String,
    val title: String,
    val kind: PlannerKind,
    val status: String,
    val timestampMillis: Long,
    val subtitle: String
) {
    companion object {
        fun from(source: String, item: CareItem): PlannerEntry {
            val kind = when (source) {
                "appointments" -> PlannerKind.APPOINTMENT
                "reminders" -> PlannerKind.REMINDER
                else -> throw IllegalArgumentException("Unsupported planner source: $source")
            }
            val rawDate = if (kind == PlannerKind.APPOINTMENT) item.startsAt else item.dueAt
            return PlannerEntry(item.id, item.title, kind, item.status, parseTimestamp(rawDate), item.visitType.ifBlank { item.frequency })
        }
    }
}

fun sortPlannerEntries(entries: List<PlannerEntry>): List<PlannerEntry> = entries
    .filter { it.status.equals("active", ignoreCase = true) && it.timestampMillis > 0L }
    .sortedBy { it.timestampMillis }

private fun parseTimestamp(value: String): Long {
    if (value.isBlank()) return 0L
    return runCatching { Instant.parse(value).toEpochMilli() }
        .recoverCatching { OffsetDateTime.parse(value).toInstant().toEpochMilli() }
        .getOrDefault(0L)
}


fun filterPlannerEntries(
    entries: List<PlannerEntry>,
    period: PlannerPeriod,
    today: LocalDate = LocalDate.now(),
    zone: ZoneId = ZoneId.systemDefault(),
    nowMillis: Long = System.currentTimeMillis()
): List<PlannerEntry> {
    val active = sortPlannerEntries(entries)
    return when (period) {
        PlannerPeriod.ALL -> active
        PlannerPeriod.UPCOMING -> active.filter { it.timestampMillis >= nowMillis }
        PlannerPeriod.TODAY -> active.filter { Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate() == today }
        PlannerPeriod.WEEK -> {
            val start = today.minusDays((today.dayOfWeek.value - 1).toLong())
            val end = start.plusDays(7)
            active.filter { val date = Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate(); !date.isBefore(start) && date.isBefore(end) }
        }
        PlannerPeriod.MONTH -> {
            val start = today.withDayOfMonth(1)
            val end = start.plusMonths(1)
            active.filter { val date = Instant.ofEpochMilli(it.timestampMillis).atZone(zone).toLocalDate(); !date.isBefore(start) && date.isBefore(end) }
        }
    }
}


fun plannerFeatureRoute(kind: PlannerKind): String = when (kind) {
    PlannerKind.APPOINTMENT -> "appointments"
    PlannerKind.REMINDER -> "reminders"
}
