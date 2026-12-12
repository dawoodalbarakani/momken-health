package com.momken.health.features

/** Stable illustration family and accent for every service, independent of locale. */
data class FeatureArtworkStyle(val family: String, val accentArgb: Long, val symbol: String)

fun featureArtworkStyle(featureId: String): FeatureArtworkStyle = when (featureId) {
    "appointments" -> FeatureArtworkStyle("calendar", 0xFF0A84FF, "▦")
    "medications" -> FeatureArtworkStyle("medication", 0xFFFF375F, "✚")
    "vaccinations" -> FeatureArtworkStyle("vaccine", 0xFF30B0C7, "✚")
    "labs" -> FeatureArtworkStyle("laboratory", 0xFF5E5CE6, "⚗")
    "imaging" -> FeatureArtworkStyle("imaging", 0xFF64D2FF, "▧")
    "procedures" -> FeatureArtworkStyle("procedure", 0xFFBF5AF2, "⌁")
    "activity" -> FeatureArtworkStyle("activity", 0xFF30D158, "↗")
    "sleep" -> FeatureArtworkStyle("sleep", 0xFF5E5CE6, "☾")
    "nutrition" -> FeatureArtworkStyle("nutrition", 0xFFFF9F0A, "◉")
    "reminders" -> FeatureArtworkStyle("reminder", 0xFFFF9F0A, "◷")
    "care-plan" -> FeatureArtworkStyle("care", 0xFF0A84FF, "☷")
    "consents" -> FeatureArtworkStyle("privacy", 0xFF8E8E93, "盾")
    "vitals" -> FeatureArtworkStyle("vitals", 0xFFFF375F, "♥")
    "allergies" -> FeatureArtworkStyle("allergy", 0xFFFF9F0A, "!")
    "conditions" -> FeatureArtworkStyle("condition", 0xFFFF375F, "+")
    "documents" -> FeatureArtworkStyle("documents", 0xFF0A84FF, "▤")
    "providers" -> FeatureArtworkStyle("provider", 0xFF30B0C7, "✚")
    "devices" -> FeatureArtworkStyle("devices", 0xFF30B0C7, "⌁")
    "health-connect" -> FeatureArtworkStyle("health-connect", 0xFF00A89D, "⇄")
    "family" -> FeatureArtworkStyle("family", 0xFFFF9F0A, "♧")
    "insurance" -> FeatureArtworkStyle("insurance", 0xFF0A84FF, "▣")
    "emergency" -> FeatureArtworkStyle("emergency", 0xFFFF375F, "!")
    "health-goals" -> FeatureArtworkStyle("goals", 0xFF30D158, "◎")
    else -> FeatureArtworkStyle("general", 0xFF8E8E93, "＋")
}
