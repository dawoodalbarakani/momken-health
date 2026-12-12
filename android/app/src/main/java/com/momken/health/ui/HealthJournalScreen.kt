package com.momken.health.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.auth.JournalEntry
import com.momken.health.auth.JournalRepository
import kotlinx.coroutines.launch

@Composable
fun HealthJournalScreen(language: String, token: String) {
    val ar = language == "ar"
    val repo = remember { JournalRepository() }
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var showMood by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var mood by remember { mutableIntStateOf(3) }
    var energy by remember { mutableIntStateOf(3) }
    var note by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var privateEntry by remember { mutableStateOf(true) }

    fun refresh() {
        scope.launch {
            loading = true; error = ""
            runCatching { repo.list(token) }.onSuccess { entries = it }.onFailure {
                error = if (ar) "تعذر تحميل دفتر الحياة. تحقق من الاتصال وحاول مجدداً." else "Could not load your journal. Check the connection and try again."
            }
            loading = false
        }
    }
    LaunchedEffect(token) { refresh() }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(if (ar) "دفتر الحياة الصحية" else "Health Journal", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(if (ar) "لحظاتك وملاحظاتك ومتابعة مزاجك في سجل واحد." else "Your moments, notes and mood check-ins in one place.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = ::refresh, enabled = !loading) { Text(if (ar) "تحديث" else "Refresh") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { mood = 3; energy = 3; note = ""; privateEntry = true; showMood = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text(if (ar) "تسجيل المزاج" else "Mood check-in") }
            OutlinedButton(onClick = { title = ""; note = ""; privateEntry = true; showNote = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text(if (ar) "ملاحظة جديدة" else "New note") }
        }
        Text(if (ar) "خصوصيتك أولاً: الإدخالات الجديدة خاصة افتراضياً." else "Privacy first: new entries are private by default.", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 12.sp)
                    OutlinedButton(onClick = ::refresh) { Text(if (ar) "إعادة المحاولة" else "Try again") }
                }
            }
        }
        if (!loading && error.isBlank() && entries.isEmpty()) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(if (ar) "ابدأ دفتر حياتك الصحية" else "Start your health journal", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text(if (ar) "أضف ملاحظة أو سجّل شعورك وطاقتك. لن تُشارك الإدخالات الخاصة." else "Add a note or record how you feel. Private entries are not shared.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(entries, key = { it.id }) { entry ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                            if (entry.isPrivate) Text(if (ar) "خاص" else "Private", color = MaterialTheme.colorScheme.primary, fontSize = 10.sp)
                        }
                        if (entry.category == "mood" && entry.moodScore != null && entry.energyScore != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistChip(onClick = {}, label = { Text("${if (ar) "المزاج" else "Mood"}: ${moodScoreLabel(entry.moodScore, language)}") })
                                AssistChip(onClick = {}, label = { Text("${if (ar) "الطاقة" else "Energy"}: ${energyScoreLabel(entry.energyScore, language)}") })
                            }
                        }
                        if (entry.note.isNotBlank()) Text(entry.note, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(entry.occurredAt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                }
            }
        }
    }

    if (showMood) AlertDialog(
        onDismissRequest = { if (!saving) showMood = false },
        title = { Text(if (ar) "كيف تشعر اليوم؟" else "How are you feeling today?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ScorePicker(if (ar) "المزاج" else "Mood", mood, { mood = it }, language, false)
                ScorePicker(if (ar) "الطاقة" else "Energy", energy, { energy = it }, language, true)
                OutlinedTextField(value = note, onValueChange = { if (it.length <= 2000) note = it }, label = { Text(if (ar) "ملاحظة اختيارية" else "Optional note") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = privateEntry, onCheckedChange = { privateEntry = it })
                    Text(if (ar) "إدخال خاص" else "Keep this entry private", fontSize = 12.sp)
                }
            }
        },
        confirmButton = { Button(enabled = !saving && MoodEnergyDraft(mood, energy, note).isValid(), onClick = {
            scope.launch { saving = true; runCatching { repo.createMoodEntry(token, if (ar) "تسجيل المزاج والطاقة" else "Mood and energy check-in", mood, energy, note, privateEntry) }.onSuccess { entries = listOf(it) + entries; showMood = false }.onFailure { error = if (ar) "تعذر حفظ الإدخال." else "Could not save this entry." }; saving = false }
        }) { Text(if (saving) (if (ar) "جارٍ الحفظ…" else "Saving…") else (if (ar) "حفظ" else "Save")) } },
        dismissButton = { TextButton(onClick = { showMood = false }, enabled = !saving) { Text(if (ar) "إلغاء" else "Cancel") } }
    )

    if (showNote) AlertDialog(
        onDismissRequest = { if (!saving) showNote = false },
        title = { Text(if (ar) "ملاحظة في دفتر الحياة" else "Journal note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { if (it.length <= 120) title = it }, label = { Text(if (ar) "العنوان" else "Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = note, onValueChange = { if (it.length <= 2000) note = it }, label = { Text(if (ar) "التفاصيل" else "Details") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checked = privateEntry, onCheckedChange = { privateEntry = it }); Text(if (ar) "إدخال خاص" else "Keep this entry private", fontSize = 12.sp) }
            }
        },
        confirmButton = { Button(enabled = !saving && title.isNotBlank(), onClick = {
            scope.launch { saving = true; runCatching { repo.createNoteEntry(token, title, note, privateEntry) }.onSuccess { entries = listOf(it) + entries; showNote = false }.onFailure { error = if (ar) "تعذر حفظ الملاحظة." else "Could not save the note." }; saving = false }
        }) { Text(if (saving) (if (ar) "جارٍ الحفظ…" else "Saving…") else (if (ar) "حفظ" else "Save")) } },
        dismissButton = { TextButton(onClick = { showNote = false }, enabled = !saving) { Text(if (ar) "إلغاء" else "Cancel") } }
    )
}

@Composable
private fun ScorePicker(title: String, score: Int, onScore: (Int) -> Unit, language: String, energy: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (1..5).forEach { value ->
                FilterChip(selected = score == value, onClick = { onScore(value) }, label = { Text(value.toString()) })
            }
        }
        Text(if (energy) energyScoreLabel(score, language) else moodScoreLabel(score, language), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
