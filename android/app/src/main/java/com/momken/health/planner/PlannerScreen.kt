package com.momken.health.planner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.auth.CareItem
import com.momken.health.auth.CareRepository
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun plannerText(ar: String, en: String, language: String) = if (language == "ar") ar else en

@Composable
fun PlannerScreen(language: String, token: String, onOpenFeature: (String) -> Unit) {
    val repository = remember { CareRepository() }
    var appointments by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    var reminders by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    var medications by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PlannerPeriod.UPCOMING) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        loading = true
        error = ""
        scope.launch {
            val results = listOf("appointments", "reminders", "medications").map { kind ->
                kind to runCatching { repository.list(token, kind) }
            }
            results.forEach { (kind, result) -> result.onSuccess { rows ->
                when (kind) { "appointments" -> appointments = rows; "reminders" -> reminders = rows; "medications" -> medications = rows }
            }.onFailure { if (error.isBlank()) error = it.message ?: "Unable to load plan" } }
            loading = false
        }
    }

    LaunchedEffect(token) { refresh() }
    val entries = remember(appointments, reminders) {
        sortPlannerEntries(appointments.map { PlannerEntry.from("appointments", it) } + reminders.map { PlannerEntry.from("reminders", it) })
    }
    val now = System.currentTimeMillis()
    val visibleEntries = filterPlannerEntries(entries, filter, nowMillis = now)
    val activeMedications = medications.filter { it.status == "active" }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plannerText("مواعيدك وتذكيراتك وأدويتك في مكان واحد.", "Your appointments, reminders and medicines in one place.", language), Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                TextButton(onClick = ::refresh, enabled = !loading) { Text(plannerText("تحديث", "Refresh", language)) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                PlannerSummaryCard(plannerText("مواعيد قادمة", "Appointments", language), appointments.count { it.status == "active" }.toString(), Modifier.weight(1f), "calendar")
                PlannerSummaryCard(plannerText("تذكيرات نشطة", "Reminders", language), reminders.count { it.status == "active" }.toString(), Modifier.weight(1f), "reminder")
                PlannerSummaryCard(plannerText("أدوية نشطة", "Medications", language), activeMedications.size.toString(), Modifier.weight(1f), "medication")
            }
        }
        item {
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(plannerText("إضافة إلى خطتك", "Add to your plan", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onOpenFeature("appointments") }, modifier = Modifier.weight(1f)) { Text(plannerText("موعد", "Appointment", language), fontSize = 11.sp) }
                        OutlinedButton(onClick = { onOpenFeature("reminders") }, modifier = Modifier.weight(1f)) { Text(plannerText("تذكير", "Reminder", language), fontSize = 11.sp) }
                        OutlinedButton(onClick = { onOpenFeature("medications") }, modifier = Modifier.weight(1f)) { Text(plannerText("دواء", "Medication", language), fontSize = 11.sp) }
                    }
                }
            }
        }
        item {
            Text(plannerText("الجدول", "Schedule", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                listOf(
                    PlannerPeriod.TODAY to plannerText("اليوم", "Today", language),
                    PlannerPeriod.WEEK to plannerText("هذا الأسبوع", "This week", language),
                    PlannerPeriod.MONTH to plannerText("هذا الشهر", "This month", language),
                    PlannerPeriod.UPCOMING to plannerText("القادمة", "Upcoming", language),
                    PlannerPeriod.ALL to plannerText("الكل", "All", language)
                ).forEach { (key, title) ->
                    if (filter == key) Button(onClick = { filter = key }) { Text(title) } else OutlinedButton(onClick = { filter = key }) { Text(title) }
                }
            }
        }
        if (loading) item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator() } }
        if (error.isNotBlank()) item {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            TextButton(onClick = ::refresh) { Text(plannerText("إعادة المحاولة", "Try again", language)) }
        }
        if (!loading && visibleEntries.isEmpty() && error.isBlank()) item {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(plannerText("لا توجد عناصر في هذا الجدول بعد", "Nothing scheduled here yet", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(plannerText("أضف موعداً أو تذكيراً ليظهر هنا.", "Add an appointment or reminder to see it here.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
        items(visibleEntries, key = { "${it.kind}-${it.id}" }) { entry ->
            PlannerEntryCard(entry, language) { onOpenFeature(plannerFeatureRoute(entry.kind)) }
        }
        item {
            Text(plannerText("الأدوية الحالية", "Current medications", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (activeMedications.isEmpty()) Text(plannerText("لا توجد أدوية نشطة مسجلة.", "No active medications recorded.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        items(activeMedications, key = { "med-${it.id}" }) { medication ->
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text(medication.medicationName.ifBlank { medication.title }, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                    Text(listOf(medication.dose, medication.frequency).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { plannerText("تفاصيل الجرعة غير متاحة", "Dose details unavailable", language) }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun PlannerSummaryCard(title: String, value: String, modifier: Modifier, type: String) {
    Card(modifier, shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            when (type) {
                "calendar" -> androidx.compose.material3.Icon(Icons.Default.CalendarMonth, null, tint = MaterialTheme.colorScheme.primary)
                "reminder" -> androidx.compose.material3.Icon(Icons.Default.NotificationsActive, null, tint = MaterialTheme.colorScheme.primary)
                else -> androidx.compose.material3.Icon(Icons.Default.Medication, null, tint = MaterialTheme.colorScheme.primary)
            }
            Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 2)
        }
    }
}

@Composable
private fun PlannerEntryCard(entry: PlannerEntry, language: String, onClick: () -> Unit) {
    val date = remember(entry.timestampMillis, language) {
        val locale = if (language == "ar") Locale.forLanguageTag("ar") else Locale.ENGLISH
        DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm", locale).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(entry.timestampMillis))
    }
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), tonalElevation = 0.dp, shadowElevation = 1.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp)) {
                Text(if (entry.kind == PlannerKind.APPOINTMENT) "▦" else "◷", Modifier.padding(horizontal = 13.dp, vertical = 11.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 19.sp)
            }
            Column(Modifier.weight(1f)) {
                Text(entry.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(if (entry.kind == PlannerKind.APPOINTMENT) plannerText("موعد طبي", "Appointment", language) else plannerText("تذكير", "Reminder", language), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                Text(date, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}
