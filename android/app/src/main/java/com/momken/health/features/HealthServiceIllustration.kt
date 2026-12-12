package com.momken.health.features

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.momken.health.R

/** Stable per-service artwork asset; each image is a character-led healthcare scene. */
fun featureIllustrationAssetName(featureId: String): String =
    "health_service_${featureId.replace('-', '_')}"

private fun featureIllustrationResource(featureId: String): Int = when (featureId) {
    "appointments" -> R.drawable.health_service_appointments
    "medications" -> R.drawable.health_service_medications
    "vaccinations" -> R.drawable.health_service_vaccinations
    "labs" -> R.drawable.health_service_labs
    "imaging" -> R.drawable.health_service_imaging
    "procedures" -> R.drawable.health_service_procedures
    "activity" -> R.drawable.health_service_activity
    "sleep" -> R.drawable.health_service_sleep
    "nutrition" -> R.drawable.health_service_nutrition
    "reminders" -> R.drawable.health_service_reminders
    "care-plan" -> R.drawable.health_service_care_plan
    "consents" -> R.drawable.health_service_consents
    "vitals" -> R.drawable.health_service_vitals
    "allergies" -> R.drawable.health_service_allergies
    "conditions" -> R.drawable.health_service_conditions
    "documents" -> R.drawable.health_service_documents
    "providers" -> R.drawable.health_service_providers
    "devices" -> R.drawable.health_service_devices
    "family" -> R.drawable.health_service_family
    "insurance" -> R.drawable.health_service_insurance
    "emergency" -> R.drawable.health_service_emergency
    "health-connect" -> R.drawable.health_service_health_connect
    "health-goals" -> R.drawable.health_service_health_goals
    else -> R.drawable.health_service_providers
}

@Composable
fun HealthServiceIllustration(featureId: String, modifier: Modifier = Modifier, height: Dp = 220.dp) {
    Image(
        painter = painterResource(featureIllustrationResource(featureId)),
        contentDescription = null,
        modifier = modifier.fillMaxWidth().height(height),
        contentScale = ContentScale.Fit
    )
}
