package com.momken.health

enum class DrugSearchState { IDLE, LOADING, ERROR, EMPTY, RESULTS }

/** Prevents late responses from an older search from replacing newer screen state. */
class DrugSearchRequestGate {
    private var generation = 0L

    fun begin(): Long {
        generation += 1
        return generation
    }

    fun invalidate() {
        generation += 1
    }

    fun isCurrent(request: Long): Boolean = request == generation
}

fun drugSearchState(loading: Boolean, error: Boolean, resultCount: Int, hasSearched: Boolean): DrugSearchState = when {
    loading -> DrugSearchState.LOADING
    error -> DrugSearchState.ERROR
    !hasSearched -> DrugSearchState.IDLE
    resultCount == 0 -> DrugSearchState.EMPTY
    else -> DrugSearchState.RESULTS
}

fun normalizeDrugBarcode(value: String): String = buildString {
    value.forEach { char ->
        val digit = char.digitToIntOrNull()
        if (digit != null && length < 14) append(('0'.code + digit).toChar())
    }
}
fun isValidDrugBarcode(value: String): Boolean {
    if (value.length !in setOf(8, 12, 13, 14) || value.any { !it.isDigit() }) return false
    val digits = value.map { it.digitToInt() }
    val weightedSum = digits.dropLast(1).asReversed().mapIndexed { index, digit ->
        digit * if (index % 2 == 0) 3 else 1
    }.sum()
    val expectedCheckDigit = (10 - weightedSum % 10) % 10
    return digits.last() == expectedCheckDigit
}

fun shouldSearchMedicationCatalog(query: String): Boolean = query.trim().length >= 3
