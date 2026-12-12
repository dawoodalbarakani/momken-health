package com.momken.health

enum class MedicationListBucket { CURRENT, PREVIOUS }

fun medicationListBucket(status: String): MedicationListBucket = when (status.trim().lowercase()) {
    "completed", "expired", "discontinued", "stopped", "cancelled", "canceled", "inactive" -> MedicationListBucket.PREVIOUS
    else -> MedicationListBucket.CURRENT
}

enum class CareListLoadState { LOADING, ERROR, EMPTY, CONTENT }

fun careListLoadState(loading: Boolean, error: Boolean, itemCount: Int): CareListLoadState = when {
    loading -> CareListLoadState.LOADING
    error -> CareListLoadState.ERROR
    itemCount == 0 -> CareListLoadState.EMPTY
    else -> CareListLoadState.CONTENT
}
