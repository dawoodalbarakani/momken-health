package com.momken.health.features

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.momken.health.notifications.ReminderScheduler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.momken.health.ui.HealthTokens
import com.momken.health.ui.HealthModalSheet
import com.momken.health.auth.CareRepository
import com.momken.health.auth.CareItem
import kotlinx.coroutines.launch
import org.json.JSONObject

private fun label(ar: String, en: String, language: String) = if (language == "ar") ar else en

@Composable
fun HealthFeatureHub(language: String, onOpen: (String) -> Unit) {
    var selectedGroup by remember { mutableStateOf("all") }
    val groups = listOf("all" to label("الكل", "All", language), "medical" to label("الرعاية الطبية", "Medical", language), "wellness" to label("العافية", "Wellness", language), "tools" to label("أدواتي", "Tools", language))
    val features = healthFeatureCatalog.filter { selectedGroup == "all" || it.group == selectedGroup }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(label("خدماتك الصحية", "Your health services", language), fontSize = 25.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(5.dp))
            Text(label("مساحة واحدة لتنظيم الرعاية الطبية والعافية والخصوصية.", "One place to organize care, wellness and privacy.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            DemoNotice(language)
            Spacer(Modifier.height(14.dp))
            PrimaryScrollableTabRow(selectedTabIndex = groups.indexOfFirst { it.first == selectedGroup }.coerceAtLeast(0), edgePadding = 0.dp, containerColor = Color.Transparent, divider = {}) {
                groups.forEach { (id, title) -> Tab(selected = selectedGroup == id, onClick = { selectedGroup = id }, text = { Text(title) }) }
            }
        }
        items(features.chunked(2)) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { feature -> FeatureTile(feature, language, Modifier.weight(1f)) { onOpen(feature.id) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun FeatureTile(feature: HealthFeature, language: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.fillMaxWidth().heightIn(min = 132.dp).clickable(onClick = onClick), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(13.dp)) { Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Text(feature.glyph, color = MaterialTheme.colorScheme.primary, fontSize = 21.sp, fontWeight = FontWeight.Bold) } }
            Text(if (language == "ar") feature.titleAr else feature.titleEn, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
            Text(if (language == "ar") feature.descriptionAr else feature.descriptionEn, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 2)
        }
    }
}

@Composable
fun HealthFeatureDetail(featureId: String, language: String, token: String, onBack: () -> Unit) {
    val feature = featureById(featureId) ?: return
    var entries by remember(featureId, language) { mutableStateOf(demoEntriesFor(featureId, language)) }
    var showInfo by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftDetail by remember { mutableStateOf("") }
    var draftError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = label("رجوع", "Back", language), tint = MaterialTheme.colorScheme.onSurface) }
            Text(if (language == "ar") feature.titleAr else feature.titleEn, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = { showInfo = true }) { Icon(Icons.Default.HealthAndSafety, contentDescription = label("معلومات", "Information", language), tint = MaterialTheme.colorScheme.primary) }
        }
        if (featureId == "appointments") {
            AppointmentWorkflow(language, token)
        } else if (featureId == "medications") {
            MedicationWorkflow(language, token)
        } else if (featureId == "vitals" || featureId == "reminders") {
            MeasurementReminderWorkflow(featureId, language, token)
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { DemoNotice(language) }
            item {
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.padding(18.dp)) {
                        Text(if (language == "ar") feature.descriptionAr else feature.descriptionEn, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(7.dp))
                        Text(label("هذه الواجهة جاهزة للتكامل. البيانات المعروضة تجريبية ولا تمثل سجلاً صحياً.", "This screen is integration-ready. Displayed content is simulated and is not a medical record.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 19.sp)
                    }
                }
            }
            item {
                FilledTonalButton(onClick = { draftTitle = ""; draftDetail = ""; draftError = false; showAdd = true }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp)) {
                    Text(label("إضافة عنصر تجريبي +", "Add demo item +", language))
                }
            }
            items(entries) { (title, description) ->
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item {
                OutlinedButton(onClick = { showInfo = true }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) { Text(label("كيف تعمل هذه الخدمة؟", "How does this work?", language)) }
            }
        }
    }
    if (showInfo) HealthModalSheet(label("معلومات الخدمة", "Service information", language), onDismiss = { showInfo = false }) {
        Text(label("هذه الشاشة تستخدم حالات وبيانات توضيحية فقط. لن يتم حفظ أو إرسال أي معلومة صحية حتى ربط واجهة الخدمة الفعلية.", "This screen uses illustrative states and data only. No health information is saved or sent until the real service API is connected.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 20.sp)
        Button(onClick = { showInfo = false }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(label("حسنًا", "Got it", language)) }
    }
    if (showAdd) HealthModalSheet(label("إضافة عنصر تجريبي", "Add demo item", language), onDismiss = { showAdd = false }) {
        Text(label("سيبقى هذا العنصر داخل الشاشة الحالية ولن يُرسل إلى خادم.", "This item stays in this screen and is not sent to a server.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(value = draftTitle, onValueChange = { draftTitle = it; draftError = false }, modifier = Modifier.fillMaxWidth(), label = { Text(label("العنوان", "Title", language)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
        OutlinedTextField(value = draftDetail, onValueChange = { draftDetail = it; draftError = false }, modifier = Modifier.fillMaxWidth(), label = { Text(label("التفاصيل", "Details", language)) }, minLines = 2, shape = RoundedCornerShape(14.dp))
        if (draftError) Text(label("أدخل العنوان والتفاصيل", "Enter both title and details", language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(onClick = { val entry = buildDemoEntry(draftTitle, draftDetail); if (entry == null) draftError = true else { entries = listOf(entry) + entries; showAdd = false } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(label("إضافة", "Add", language)) }
    }
}

@Composable
private fun DemoNotice(language: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ⓘ", color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(9.dp))
            Text(label("وضع تجريبي — المحتوى ليس بيانات طبية حقيقية", "Demo mode — content is not real medical data", language), color = MaterialTheme.colorScheme.onSecondaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Preview(name = "Health services · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HealthFeatureHubArabicPreview() {
    MaterialTheme { HealthFeatureHub("ar", onOpen = {}) }
}

@Preview(name = "Health services · English", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HealthFeatureHubEnglishPreview() {
    MaterialTheme { HealthFeatureHub("en", onOpen = {}) }
}

@Preview(name = "Medication feature · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun MedicationFeaturePreview() {
    MaterialTheme { HealthFeatureDetail("medications", "ar", "", onBack = {}) }
}


@Composable
private fun AppointmentWorkflow(language: String, token: String) {
    var date by remember { mutableStateOf(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Aden")).plusDays(1).toString()) }
    var time by remember { mutableStateOf("09:00") }
    var type by remember { mutableStateOf("follow-up") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    LaunchedEffect(token) { if (token.isNotBlank()) { loading = true; runCatching { repo.list(token, "appointments") }.onSuccess { items = it }.onFailure { error = it.message ?: "API error" }; loading = false } }
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label("موعد جديد", "New appointment", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label("سيُحفظ الموعد في حسابك على الخادم.", "Your appointment will be saved to your account on the server.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(date, { date = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("التاريخ (YYYY-MM-DD)", "Date (YYYY-MM-DD)", language)) }, singleLine = true)
        OutlinedTextField(time, { time = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("الوقت (24 ساعة)", "Time (24-hour)", language)) }, singleLine = true)
        Text(label("نوع الزيارة", "Visit type", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("consultation" to label("استشارة", "Consultation", language), "follow-up" to label("متابعة", "Follow-up", language), "checkup" to label("فحص عام", "General check-up", language)).forEach { (v, t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(type == v, { type = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !saving && token.isNotBlank(), onClick = { val draft = AppointmentDraft(date.trim(), time.trim(), type); if (!draft.isValid()) error = label("تحقق من التاريخ والوقت", "Check date and time", language) else { saving = true; error = ""; scope.launch { runCatching { repo.create(token, "appointments", JSONObject().put("title", label("موعد طبي", "Medical appointment", language)).put("starts_at", "${date}T${time}:00+03:00").put("visit_type", type)) }.onSuccess { items = listOf(it) + items }.onFailure { error = it.message ?: "API error" }; saving = false } } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ الموعد", "Save appointment", language)) }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        Text(label("مواعيدك المحفوظة", "Your saved appointments", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        CareItemList("appointments", language, token, items) { items = it }
    }
}

@Composable
private fun MedicationWorkflow(language: String, token: String) {
    var name by remember { mutableStateOf("") }; var dose by remember { mutableStateOf("") }; var frequency by remember { mutableStateOf("daily") }
    var error by remember { mutableStateOf("") }; var saving by remember { mutableStateOf(false) }; var loading by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    LaunchedEffect(token) { if (token.isNotBlank()) { loading = true; runCatching { repo.list(token, "medications") }.onSuccess { items = it }.onFailure { error = it.message ?: "API error" }; loading = false } }
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label("الأدوية", "Medications", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label("سجل المعلومات كما وصفها مختصك. لا يقترح التطبيق أدوية أو جرعات.", "Record medication exactly as prescribed. The app does not recommend medicines or doses.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(name, { name = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("اسم الدواء", "Medication name", language)) }, singleLine = true)
        OutlinedTextField(dose, { dose = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("الجرعة كما وصفها الطبيب", "Dose as prescribed", language)) }, singleLine = true)
        Text(label("التكرار", "Frequency", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("daily" to label("يومياً", "Daily", language), "twice" to label("مرتين يومياً", "Twice daily", language), "as-needed" to label("عند الحاجة", "As needed", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(frequency == v, { frequency = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !saving && token.isNotBlank(), onClick = { if (name.isBlank() || dose.isBlank()) error = label("أدخل اسم الدواء والجرعة", "Enter medication and dose", language) else { saving = true; error = ""; scope.launch { runCatching { repo.create(token, "medications", JSONObject().put("title", name.trim()).put("medication_name", name.trim()).put("dose", dose.trim()).put("frequency", frequency)) }.onSuccess { items = listOf(it) + items; name = ""; dose = "" }.onFailure { error = it.message ?: "API error" }; saving = false } } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ الدواء", "Save medication", language)) }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        Text(label("قائمة أدويتك", "Your medication list", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        CareItemList("medications", language, token, items) { items = it }
    }
}

@Composable
private fun MeasurementReminderWorkflow(featureId: String, language: String, token: String) {
    val measurements = featureId == "vitals"; val kind = if (measurements) "measurements" else "reminders"
    var title by remember { mutableStateOf("") }; var metric by remember { mutableStateOf("weight_kg") }; var value by remember { mutableStateOf("") }; var unit by remember { mutableStateOf("kg") }; var due by remember { mutableStateOf(java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Aden")).plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0).toString()) }
    var error by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }; var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(token, kind) { if (token.isNotBlank()) { loading = true; runCatching { repo.list(token, kind) }.onSuccess { synced -> items = synced; if (kind == "reminders") synced.filter { it.status == "active" && it.dueAt.isNotBlank() }.forEach { ReminderScheduler.schedule(context, it.id, it.title, it.dueAt) } }.onFailure { error = it.message ?: "API error" }; loading = false } }
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(if (measurements) label("القياسات الصحية", "Health measurements", language) else label("التذكيرات", "Reminders", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (measurements) {
            listOf("weight_kg" to "kg", "height_cm" to "cm", "heart_rate_bpm" to "bpm", "temperature_c" to "°C", "oxygen_saturation_pct" to "%", "blood_pressure_systolic" to "mmHg", "blood_pressure_diastolic" to "mmHg").forEach { (m,u) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(metric == m, { metric = m; unit = u }); Text("$m ($u)", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp) } }
            OutlinedTextField(value, { value = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("القيمة", "Value", language)) }, singleLine = true)
        } else {
            OutlinedTextField(title, { title = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("عنوان التذكير", "Reminder title", language)) }, singleLine = true)
            OutlinedTextField(due, { due = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("موعد التذكير (ISO 8601)", "Reminder time (ISO 8601)", language)) }, singleLine = true)
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !saving && token.isNotBlank(), onClick = { val payload = if (measurements) JSONObject().put("title", metric).put("metric", metric).put("value", value.toDoubleOrNull() ?: 0.0).put("unit", unit).put("source", "manual") else JSONObject().put("title", title.trim()).put("due_at", due); if ((measurements && value.toDoubleOrNull() == null) || (!measurements && title.isBlank())) error = label("تحقق من البيانات المدخلة", "Check the entered data", language) else { if (!measurements && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS); saving = true; error = ""; scope.launch { runCatching { repo.create(token, kind, payload) }.onSuccess { saved -> items = listOf(saved) + items; if (!measurements) ReminderScheduler.schedule(context, saved.id, saved.title, saved.dueAt); title = ""; value = "" }.onFailure { error = it.message ?: "API error" }; saving = false } } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ", "Save", language)) }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        if (measurements) MeasurementHistoryChart(items, language)
        CareItemList(kind, language, token, items) { items = it }
    }
}

@Composable
private fun MeasurementHistoryChart(items: List<CareItem>, language: String) {
    val history = items.filter { it.value.isFinite() && it.value > 0 }.sortedBy { it.id }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label("المخطط التاريخي للقياسات", "Measurement history", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        if (history.isEmpty()) {
            Text(label("أضف قياسات موثقة لعرض الاتجاه التاريخي.", "Add measurements to see the historical trend.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        } else {
            history.groupBy { it.metric }.forEach { (metric, points) ->
                val series = points.takeLast(30)
                val chartColor = MaterialTheme.colorScheme.primary
                val chartTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                val readingLabel = label("قراءة", "readings", language)
                Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(metric.replace('_', ' '), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(100.dp).padding(vertical = 8.dp)) {
                            if (series.size >= 2) {
                                val min = series.minOf { it.value }; val max = series.maxOf { it.value }
                                val range = (max - min).takeIf { it > 0 } ?: 1.0
                                val path = androidx.compose.ui.graphics.Path()
                                series.forEachIndexed { index, point ->
                                    val x = size.width * index / (series.size - 1).toFloat()
                                    val y = size.height - (((point.value - min) / range).toFloat() * size.height)
                                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(path, chartColor, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                            } else if (series.size == 1) {
                                drawCircle(chartColor, radius = 5.dp.toPx(), center = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2))
                            }
                        }
                        Text("${series.last().value} ${series.last().unit} · ${series.size} $readingLabel", color = chartTextColor, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}


@Composable
private fun CareItemList(kind: String, language: String, token: String, items: List<CareItem>, onItemsChanged: (List<CareItem>) -> Unit) {
    var selected by remember { mutableStateOf<CareItem?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope(); val context = LocalContext.current
    items.forEach { item ->
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (kind == "medications") item.medicationName.ifBlank { item.title } else item.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text(when(kind) { "appointments" -> "${item.startsAt} · ${item.visitType}"; "medications" -> "${item.dose} · ${item.frequency}"; "measurements" -> "${item.value} ${item.unit}"; else -> item.dueAt }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                IconButton(onClick = { selected=item; title=if(kind=="medications") item.medicationName.ifBlank { item.title } else item.title; dose=item.dose; error=""; deleting=false }) { Icon(Icons.Default.Edit, contentDescription=label("تعديل","Edit",language), tint=MaterialTheme.colorScheme.primary) }
                IconButton(onClick = { selected=item; deleting=true; error="" }) { Icon(Icons.Default.Delete, contentDescription=label("حذف","Delete",language), tint=MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (selected != null) HealthModalSheet(if (deleting) label("حذف السجل", "Delete record", language) else label("تعديل السجل", "Edit record", language), onDismiss = { selected=null }) {
        if (deleting) Text(label("هل تريد حذف هذا السجل نهائيًا؟", "Do you want to permanently delete this record?", language), color=MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            OutlinedTextField(title,{title=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("العنوان","Title",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
            if(kind=="medications") OutlinedTextField(dose,{dose=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("الجرعة","Dose",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
        }
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,fontSize=12.sp)
        Button(enabled=!busy,onClick={val item=selected!!;busy=true;scope.launch {
            runCatching {
                if(deleting) { repo.delete(token,kind,item.id); if(kind=="reminders") ReminderScheduler.cancel(context,item.id); null }
                else {
                    val payload=JSONObject().put("title",title.trim())
                    when(kind) {
                        "appointments" -> payload.put("starts_at",item.startsAt).put("visit_type",item.visitType)
                        "medications" -> payload.put("medication_name",title.trim()).put("dose",dose.trim()).put("frequency",item.frequency)
                        "measurements" -> payload.put("metric",item.metric).put("value",item.value).put("unit",item.unit).put("source",item.source)
                        "reminders" -> payload.put("due_at",item.dueAt).put("notes",item.notes)
                    }
                    val updated=repo.update(token,kind,item.id,payload); if(kind=="reminders") ReminderScheduler.schedule(context,updated.id,updated.title,updated.dueAt); updated
                }
            }.onSuccess { updated -> onItemsChanged(if(deleting) items.filterNot { it.id==item.id } else items.map { if(it.id==item.id) updated!! else it }); selected=null }.onFailure { error=it.message?:"Request failed" }
            busy=false
        }},modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(14.dp)) { Text(if(busy) label("جارٍ التنفيذ…","Working…",language) else if(deleting) label("تأكيد الحذف","Confirm delete",language) else label("حفظ التعديلات","Save changes",language)) }
    }
}
