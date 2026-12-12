package com.momken.health.ui

import com.momken.health.auth.GoalProgressEntry
import java.time.Instant

fun sortGoalProgressEntries(entries: List<GoalProgressEntry>): List<GoalProgressEntry> =
    entries.sortedWith(compareBy<GoalProgressEntry> { runCatching { Instant.parse(it.recordedAt).toEpochMilli() }.getOrDefault(Long.MAX_VALUE) }.thenBy { it.id })
