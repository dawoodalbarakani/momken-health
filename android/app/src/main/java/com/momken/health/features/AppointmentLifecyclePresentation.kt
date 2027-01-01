package com.momken.health.features

import java.time.Instant
import java.time.OffsetDateTime

/** Outcome actions are available only for confirmed bookings after the scheduled end. */
fun canRecordAppointmentOutcome(
    status: String,
    endsAt: String,
    now: Instant = Instant.now()
): Boolean {
    if (status != "confirmed") return false
    val end = runCatching { OffsetDateTime.parse(endsAt).toInstant() }.getOrNull() ?: return false
    return !end.isAfter(now)
}
