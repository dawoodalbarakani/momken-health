package com.momken.health.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.auth.ActivityRepository
import com.momken.health.auth.PatientActivityEvent
import kotlinx.coroutines.launch

enum class ActivityContentState { LOADING, ERROR, EMPTY, CONTENT }

fun activityContentState(loading: Boolean, error: String, eventCount: Int): ActivityContentState =
    when {
        loading -> ActivityContentState.LOADING
        error.isNotBlank() -> ActivityContentState.ERROR
        eventCount == 0 -> ActivityContentState.EMPTY
        else -> ActivityContentState.CONTENT
    }

@Composable
fun ActivityScreen(language: String, token: String) {
    var selected by remember { mutableStateOf("journal") }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selected == "journal", onClick = { selected = "journal" }, label = { Text(if (language == "ar") "دفتر الحياة" else "Health Journal") })
            FilterChip(selected = selected == "activity", onClick = { selected = "activity" }, label = { Text(if (language == "ar") "النشاط" else "Activity") })
        }
        if (selected == "journal") HealthJournalScreen(language, token)
        else ActivityTimelinePanel(language, token)
    }
}

@Composable
private fun ActivityTimelinePanel(language: String, token: String) {
    var events by remember { mutableStateOf<List<PatientActivityEvent>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val repo = remember { ActivityRepository() }

    fun refresh() {
        scope.launch {
            loading = true
            error = ""
            runCatching { repo.list(token) }
                .onSuccess { events = it }
                .onFailure {
                    error = if (language == "ar") "تعذر تحميل سجل النشاط. تحقق من الاتصال ثم أعد المحاولة."
                    else "Could not load activity. Check your connection and try again."
                }
            loading = false
        }
    }

    LaunchedEffect(token) { refresh() }
    val contentState = activityContentState(loading, error, events.size)
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (language == "ar") "تسلسل زمني لتغييرات ملفك ورعايتك." else "A timeline of changes to your profile and care records.", Modifier.weight(1f), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = ::refresh, enabled = !loading) { Text(if (language == "ar") "تحديث" else "Refresh") }
        }
        when (contentState) {
            ActivityContentState.LOADING -> LinearProgressIndicator(Modifier.fillMaxWidth())
            ActivityContentState.ERROR -> Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 13.sp)
                    OutlinedButton(onClick = ::refresh, enabled = !loading) { Text(if (language == "ar") "إعادة المحاولة" else "Try again") }
                }
            }
            ActivityContentState.EMPTY -> Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
                Text(if (language == "ar") "لا توجد أنشطة مسجلة بعد." else "No activity recorded yet.", Modifier.fillMaxWidth().padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ActivityContentState.CONTENT -> Unit
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(events, key = { it.id }) { event ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), tonalElevation = 0.dp, shadowElevation = 1.dp) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (language == "ar") event.summaryAr else event.summaryEn, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(event.occurredAt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}
