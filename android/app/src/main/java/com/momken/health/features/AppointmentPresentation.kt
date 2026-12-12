package com.momken.health.features

import com.momken.health.auth.CareItem
import java.time.Instant
import java.time.OffsetDateTime

enum class AppointmentBucket { UPCOMING, PAST, CANCELLED }

fun appointmentBucket(status: String, startsAt: String, now: Instant = Instant.now()): AppointmentBucket {
    if (status == "cancelled") return AppointmentBucket.CANCELLED
    if (status == "completed" || status == "archived") return AppointmentBucket.PAST
    val instant = runCatching { OffsetDateTime.parse(startsAt).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(startsAt) }.getOrNull()
    return if (instant == null || instant.isAfter(now)) AppointmentBucket.UPCOMING else AppointmentBucket.PAST
}

fun filterAppointments(items: List<CareItem>, bucket: AppointmentBucket, now: Instant = Instant.now()): List<CareItem> {
    val matching = items.filter { appointmentBucket(it.status, it.startsAt, now) == bucket }
    fun scheduledAt(item: CareItem): Instant = runCatching { OffsetDateTime.parse(item.startsAt).toInstant() }.getOrNull()
        ?: runCatching { Instant.parse(item.startsAt) }.getOrNull()
        ?: if (bucket == AppointmentBucket.UPCOMING) Instant.MAX else Instant.MIN
    return if (bucket == AppointmentBucket.UPCOMING) matching.sortedBy(::scheduledAt) else matching.sortedByDescending(::scheduledAt)
}
