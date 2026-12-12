package com.momken.health.features

import androidx.compose.runtime.staticCompositionLocalOf

data class HealthOperationFeedback(val success: Boolean, val message: String)

fun healthOperationFeedback(success: Boolean, message: String, language: String): HealthOperationFeedback {
    val fallback = when {
        success && language == "ar" -> "تمت العملية بنجاح."
        success -> "The operation completed successfully."
        language == "ar" -> "تعذر إكمال العملية. حاول مرة أخرى."
        else -> "The operation could not be completed. Please try again."
    }
    return HealthOperationFeedback(success, message.trim().ifBlank { fallback })
}

val LocalHealthOperationFeedback = staticCompositionLocalOf<(Boolean, String) -> Unit> { { _, _ -> } }
