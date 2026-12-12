package com.momken.health.ui

data class MoodEnergyDraft(val moodScore: Int, val energyScore: Int, val note: String) {
    fun isValid(): Boolean = moodScore in 1..5 && energyScore in 1..5 && note.length <= 2000
    fun normalizedNote(): String = note.trim()
}

fun moodScoreLabel(score: Int, language: String): String {
    if (score !in 1..5) return if (language == "ar") "غير محدد" else "Not set"
    val labels = if (language == "ar") listOf("", "صعب جداً", "صعب", "متوسط", "جيد", "ممتاز") else listOf("", "Very low", "Low", "Okay", "Good", "Excellent")
    return labels.getOrNull(score) ?: if (language == "ar") "غير محدد" else "Not set"
}

fun energyScoreLabel(score: Int, language: String): String {
    if (score !in 1..5) return if (language == "ar") "غير محدد" else "Not set"
    val labels = if (language == "ar") listOf("", "منخفضة جداً", "منخفضة", "متوسطة", "جيدة", "مرتفعة") else listOf("", "Very low", "Low", "Moderate", "Good", "High")
    return labels.getOrNull(score) ?: if (language == "ar") "غير محدد" else "Not set"
}
