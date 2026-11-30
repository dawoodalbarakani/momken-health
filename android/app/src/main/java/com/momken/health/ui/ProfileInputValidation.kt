package com.momken.health.ui

private val ISO_DATE_SHAPE = Regex("\\d{4}-\\d{2}-\\d{2}")

fun isValidOptionalIsoDate(value: String): Boolean = value.isBlank() || ISO_DATE_SHAPE.matches(value)
