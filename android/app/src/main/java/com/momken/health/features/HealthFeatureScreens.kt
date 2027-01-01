package com.momken.health.features

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.graphics.BitmapFactory
import androidx.core.content.ContextCompat
import com.momken.health.notifications.ReminderScheduler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.momken.health.ui.HealthTokens
import com.momken.health.ui.HealthModalSheet
import com.momken.health.auth.CareRepository
import com.momken.health.auth.CareItem
import com.momken.health.auth.ProviderProfile
import com.momken.health.auth.AvailabilitySlot
import com.momken.health.auth.AppointmentBooking
import com.momken.health.auth.GoalProgressEntry
import com.momken.health.auth.canManageProviderAppointments
import com.momken.health.ui.sortGoalProgressEntries
import com.momken.health.healthconnect.HealthConnectWorkflow
import com.momken.health.BuildConfig
import com.momken.health.MedicationListBucket
import com.momken.health.CareListLoadState
import com.momken.health.careListLoadState
import com.momken.health.medicationListBucket
import com.momken.health.MedicationLocalStore
import com.momken.health.nextMedicationReminderIso
import com.momken.health.auth.DrugRepository
import com.momken.health.auth.DrugProduct
import com.momken.health.normalizeDrugBarcode
import com.momken.health.isValidDrugBarcode
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.LocalDate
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
    Surface(modifier.fillMaxWidth().heightIn(min = 142.dp).clickable(onClick = onClick), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(23.dp), tonalElevation = 0.dp, shadowElevation = 1.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(15.dp)) { Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) { FeatureServiceIcon(feature.id, Modifier.size(30.dp)) } }
            Text(if (language == "ar") feature.titleAr else feature.titleEn, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
            Text(if (language == "ar") feature.descriptionAr else feature.descriptionEn, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 16.sp, maxLines = 2)
        }
    }
}

@Composable
fun HealthFeatureDetail(featureId: String, language: String, token: String, roles: List<String> = emptyList(), onInfo: () -> Unit) {
    val reportOperation = LocalHealthOperationFeedback.current
    val feature = featureById(featureId) ?: return
    var entries by remember(featureId, language) { mutableStateOf(demoEntriesFor(featureId, language)) }
    var showAdd by remember { mutableStateOf(false) }
    var draftTitle by remember { mutableStateOf("") }
    var draftDetail by remember { mutableStateOf("") }
    var draftError by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        if (featureId == "appointments") {
            AppointmentWorkflow(language, token, roles)
        } else if (featureId == "medications") {
            MedicationWorkflow(language, token)
        } else if (featureId == "vitals" || featureId == "reminders") {
            MeasurementReminderWorkflow(featureId, language, token)
        } else if (featureId == "health-goals") {
            HealthGoalsWorkflow(language, token)
        } else if (featureId == "health-connect" || featureId == "devices") {
            HealthConnectWorkflow(language, token)
        } else if (featureId == "providers") {
            ProviderDirectoryWorkflow(language)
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
                OutlinedButton(onClick = onInfo, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)) { Text(label("كيف تعمل هذه الخدمة؟", "How does this work?", language)) }
            }
        }
    }
    if (showAdd) HealthModalSheet(label("إضافة عنصر تجريبي", "Add demo item", language), onDismiss = { showAdd = false }) {
        Text(label("سيبقى هذا العنصر داخل الشاشة الحالية ولن يُرسل إلى خادم.", "This item stays in this screen and is not sent to a server.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(value = draftTitle, onValueChange = { draftTitle = it; draftError = false }, modifier = Modifier.fillMaxWidth(), label = { Text(label("العنوان", "Title", language)) }, singleLine = true, shape = RoundedCornerShape(14.dp))
        OutlinedTextField(value = draftDetail, onValueChange = { draftDetail = it; draftError = false }, modifier = Modifier.fillMaxWidth(), label = { Text(label("التفاصيل", "Details", language)) }, minLines = 2, shape = RoundedCornerShape(14.dp))
        if (draftError) Text(label("أدخل العنوان والتفاصيل", "Enter both title and details", language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(onClick = { val entry = buildDemoEntry(draftTitle, draftDetail); if (entry == null) draftError = true else { entries = listOf(entry) + entries; showAdd = false; reportOperation(true, label("تمت إضافة العنصر التجريبي.", "Demo item added.", language)) } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(label("إضافة", "Add", language)) }
    }
}


@Composable
private fun FeatureServiceIcon(featureId: String, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val neutral = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val u = minOf(size.width, size.height)
        val x = size.width / 2f
        val y = size.height / 2f
        val stroke = (u * .075f).coerceAtLeast(1.5f)
        val round = androidx.compose.ui.graphics.StrokeCap.Round
        when (featureId) {
            "appointments" -> {
                drawRoundRect(ink, Offset(x-u*.30f,y-u*.25f), Size(u*.60f,u*.55f), androidx.compose.ui.geometry.CornerRadius(u*.07f), style=Stroke(stroke))
                drawLine(ink,Offset(x-u*.29f,y-u*.08f),Offset(x+u*.29f,y-u*.08f),stroke)
                drawCircle(ink,u*.035f,Offset(x-u*.15f,y+u*.10f)); drawCircle(ink,u*.035f,Offset(x,y+u*.10f)); drawCircle(ink,u*.035f,Offset(x+u*.15f,y+u*.10f))
            }
            "medications" -> {
                drawRoundRect(ink,Offset(x-u*.32f,y-u*.16f),Size(u*.64f,u*.32f),androidx.compose.ui.geometry.CornerRadius(u*.16f),style=Stroke(stroke))
                drawLine(ink,Offset(x,y-u*.15f),Offset(x,y+u*.15f),stroke)
            }
            "vaccinations" -> {
                drawLine(ink,Offset(x-u*.25f,y+u*.25f),Offset(x+u*.18f,y-u*.18f),stroke*1.4f,cap=round)
                drawLine(ink,Offset(x-u*.32f,y+u*.18f),Offset(x-u*.18f,y+u*.32f),stroke,cap=round)
                drawLine(ink,Offset(x+u*.13f,y-u*.13f),Offset(x+u*.28f,y-u*.28f),stroke,cap=round)
            }
            "labs" -> {
                drawLine(ink,Offset(x-u*.12f,y-u*.30f),Offset(x+u*.12f,y-u*.30f),stroke,cap=round)
                drawLine(ink,Offset(x-u*.07f,y-u*.30f),Offset(x-u*.07f,y-u*.05f),stroke)
                drawLine(ink,Offset(x+u*.07f,y-u*.30f),Offset(x+u*.07f,y-u*.05f),stroke)
                drawLine(ink,Offset(x-u*.07f,y-u*.05f),Offset(x-u*.28f,y+u*.24f),stroke,cap=round)
                drawLine(ink,Offset(x+u*.07f,y-u*.05f),Offset(x+u*.28f,y+u*.24f),stroke,cap=round)
                drawLine(ink,Offset(x-u*.28f,y+u*.24f),Offset(x+u*.28f,y+u*.24f),stroke,cap=round)
            }
            "imaging" -> { drawCircle(ink,u*.29f,Offset(x,y),style=Stroke(stroke)); drawCircle(ink,u*.16f,Offset(x,y),style=Stroke(stroke)); drawCircle(ink,u*.045f,Offset(x,y)) }
            "procedures" -> { drawLine(ink,Offset(x-u*.25f,y+u*.25f),Offset(x+u*.25f,y-u*.25f),stroke*1.5f,cap=round); drawLine(ink,Offset(x+u*.12f,y-u*.12f),Offset(x+u*.30f,y-u*.30f),stroke,cap=round) }
            "activity" -> {
                drawLine(ink,Offset(x-u*.34f,y),Offset(x-u*.18f,y),stroke,cap=round)
                drawLine(ink,Offset(x-u*.18f,y),Offset(x-u*.08f,y-u*.20f),stroke,cap=round)
                drawLine(ink,Offset(x-u*.08f,y-u*.20f),Offset(x+u*.05f,y+u*.20f),stroke,cap=round)
                drawLine(ink,Offset(x+u*.05f,y+u*.20f),Offset(x+u*.16f,y-u*.07f),stroke,cap=round)
                drawLine(ink,Offset(x+u*.16f,y-u*.07f),Offset(x+u*.34f,y-u*.07f),stroke,cap=round)
            }
            "sleep" -> { drawCircle(ink,u*.28f,Offset(x-u*.02f,y)); drawCircle(neutral,u*.25f,Offset(x+u*.13f,y-u*.12f)); drawCircle(ink,u*.025f,Offset(x-u*.26f,y-u*.27f)) }
            "nutrition" -> { drawOval(ink,Offset(x-u*.27f,y-u*.24f),Size(u*.54f,u*.48f),style=Stroke(stroke)); drawLine(ink,Offset(x-u*.20f,y+u*.18f),Offset(x+u*.21f,y-u*.18f),stroke,cap=round) }
            "reminders" -> {
                drawArc(ink,180f,180f,false,Offset(x-u*.27f,y-u*.24f),Size(u*.54f,u*.50f),style=Stroke(stroke))
                drawLine(ink,Offset(x-u*.27f,y),Offset(x-u*.27f,y+u*.15f),stroke); drawLine(ink,Offset(x+u*.27f,y),Offset(x+u*.27f,y+u*.15f),stroke)
                drawLine(ink,Offset(x-u*.27f,y+u*.15f),Offset(x+u*.27f,y+u*.15f),stroke,cap=round); drawCircle(ink,u*.04f,Offset(x,y+u*.28f))
            }
            "care-plan" -> { listOf(-.20f,0f,.20f).forEach { offset -> drawRoundRect(ink,Offset(x-u*.31f,y+u*offset-u*.045f),Size(u*.09f,u*.09f),androidx.compose.ui.geometry.CornerRadius(u*.02f),style=Stroke(stroke*.8f)); drawLine(ink,Offset(x-u*.13f,y+u*offset),Offset(x+u*.29f,y+u*offset),stroke*.8f,cap=round) } }
            "consents", "insurance" -> {
                drawLine(ink,Offset(x,y-u*.34f),Offset(x+u*.27f,y-u*.22f),stroke,cap=round); drawLine(ink,Offset(x+u*.27f,y-u*.22f),Offset(x+u*.22f,y+u*.10f),stroke,cap=round)
                drawLine(ink,Offset(x+u*.22f,y+u*.10f),Offset(x,y+u*.34f),stroke,cap=round); drawLine(ink,Offset(x,y+u*.34f),Offset(x-u*.22f,y+u*.10f),stroke,cap=round)
                drawLine(ink,Offset(x-u*.22f,y+u*.10f),Offset(x-u*.27f,y-u*.22f),stroke,cap=round); drawLine(ink,Offset(x-u*.27f,y-u*.22f),Offset(x,y-u*.34f),stroke,cap=round)
                if (featureId == "insurance") { drawLine(ink,Offset(x-u*.12f,y),Offset(x-u*.02f,y+u*.10f),stroke); drawLine(ink,Offset(x-u*.02f,y+u*.10f),Offset(x+u*.15f,y-u*.11f),stroke) }
            }
            "vitals" -> { drawLine(ink,Offset(x-u*.33f,y),Offset(x-u*.16f,y),stroke,cap=round); drawLine(ink,Offset(x-u*.16f,y),Offset(x-u*.06f,y-u*.20f),stroke,cap=round); drawLine(ink,Offset(x-u*.06f,y-u*.20f),Offset(x+u*.06f,y+u*.20f),stroke,cap=round); drawLine(ink,Offset(x+u*.06f,y+u*.20f),Offset(x+u*.16f,y-u*.04f),stroke,cap=round); drawLine(ink,Offset(x+u*.16f,y-u*.04f),Offset(x+u*.33f,y-u*.04f),stroke,cap=round) }
            "allergies", "emergency" -> { drawLine(ink,Offset(x,y-u*.34f),Offset(x+u*.30f,y+u*.25f),stroke); drawLine(ink,Offset(x+u*.30f,y+u*.25f),Offset(x-u*.30f,y+u*.25f),stroke); drawLine(ink,Offset(x-u*.30f,y+u*.25f),Offset(x,y-u*.34f),stroke); drawLine(ink,Offset(x,y-u*.12f),Offset(x,y+u*.08f),stroke*1.3f); drawCircle(ink,u*.025f,Offset(x,y+u*.17f)) }
            "conditions", "providers" -> { drawCircle(ink,u*.29f,Offset(x,y),style=Stroke(stroke)); drawLine(ink,Offset(x-u*.16f,y),Offset(x+u*.16f,y),stroke); drawLine(ink,Offset(x,y-u*.16f),Offset(x,y+u*.16f),stroke) }
            "documents" -> { drawRoundRect(ink,Offset(x-u*.23f,y-u*.31f),Size(u*.46f,u*.62f),androidx.compose.ui.geometry.CornerRadius(u*.04f),style=Stroke(stroke)); listOf(-.10f,.04f,.18f).forEach { offset -> drawLine(ink,Offset(x-u*.13f,y+u*offset),Offset(x+u*.13f,y+u*offset),stroke*.8f,cap=round) } }
            "devices", "health-connect" -> { drawRoundRect(ink,Offset(x-u*.22f,y-u*.30f),Size(u*.44f,u*.60f),androidx.compose.ui.geometry.CornerRadius(u*.10f),style=Stroke(stroke)); drawLine(ink,Offset(x-u*.13f,y),Offset(x-u*.04f,y),stroke); drawLine(ink,Offset(x-u*.04f,y),Offset(x+u*.03f,y-u*.12f),stroke); drawLine(ink,Offset(x+u*.03f,y-u*.12f),Offset(x+u*.13f,y+u*.10f),stroke) }
            "family" -> { drawCircle(ink,u*.10f,Offset(x-u*.16f,y-u*.13f)); drawCircle(ink,u*.10f,Offset(x+u*.16f,y-u*.13f)); drawArc(ink,180f,180f,false,Offset(x-u*.34f,y),Size(u*.34f,u*.30f),style=Stroke(stroke)); drawArc(ink,180f,180f,false,Offset(x,y),Size(u*.34f,u*.30f),style=Stroke(stroke)) }
            "health-goals" -> { drawCircle(ink,u*.31f,Offset(x,y),style=Stroke(stroke)); drawCircle(ink,u*.19f,Offset(x,y),style=Stroke(stroke)); drawCircle(ink,u*.06f,Offset(x,y)) }
            else -> { drawCircle(ink,u*.28f,Offset(x,y),style=Stroke(stroke)); drawLine(ink,Offset(x-u*.15f,y),Offset(x+u*.15f,y),stroke); drawLine(ink,Offset(x,y-u*.15f),Offset(x,y+u*.15f),stroke) }
        }
    }
}

@Composable
private fun ProviderDirectoryWorkflow(language: String) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<DemoProvider?>(null) }
    val providers = filterDemoProviders(query, language)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DemoNotice(language)
        Text(label("ابحث عن طبيب حسب الاسم أو التخصص", "Find a doctor by name or specialty", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(16.dp), label = { Text(label("الطبيب أو التخصص", "Doctor or specialty", language)) }, leadingIcon = { Icon(androidx.compose.material.icons.Icons.Default.Search, contentDescription = null) })
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(providers, key = { it.id }) { provider ->
                Surface(onClick = { selected = provider }, color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(18.dp)) { Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) { Text(provider.nameAr.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString(""), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 19.sp) } }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (language == "ar") provider.nameAr else provider.nameEn, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text(if (language == "ar") provider.specialtyAr else provider.specialtyEn, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            Text(if (language == "ar") provider.workplaceAr else provider.workplaceEn, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(label("${provider.experienceYears} سنوات خبرة · تقييم تجريبي ${provider.rating}", "${provider.experienceYears} years · demo rating ${provider.rating}", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                        }
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (providers.isEmpty()) item { EmptyCareState(label("لا توجد نتائج", "No results", language), label("جرّب اسماً أو تخصصاً آخر.", "Try another name or specialty.", language)) }
        }
    }
    selected?.let { provider -> HealthModalSheet(label("ملف الطبيب", "Doctor profile", language), onDismiss = { selected = null }) {
        HealthServiceIllustration("providers", Modifier.height(126.dp))
        Text(if (language == "ar") provider.nameAr else provider.nameEn, color = MaterialTheme.colorScheme.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(if (language == "ar") provider.specialtyAr else provider.specialtyEn, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Text(if (language == "ar") provider.workplaceAr else provider.workplaceEn, color = MaterialTheme.colorScheme.onSurfaceVariant)
        DemoNotice(language)
        Text(label("هذا ملف تجريبي للعرض فقط. لا يوجد حجز فعلي أو تواصل مع طبيب من هذه النسخة.", "This is a demo profile only. No real appointment or doctor contact is available in this build.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Button(onClick = { selected = null }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text(label("إغلاق", "Close", language)) }
    } }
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
    MaterialTheme { HealthFeatureDetail("medications", "ar", "", onInfo = {}) }
}



@Composable
private fun HealthGoalsWorkflow(language: String, token: String) {
    val reportOperation = LocalHealthOperationFeedback.current
    var title by remember { mutableStateOf("") }
    var goalType by remember { mutableStateOf("activity") }
    var target by remember { mutableStateOf("30") }
    var current by remember { mutableStateOf("0") }
    var unit by remember { mutableStateOf("minutes") }
    var frequency by remember { mutableStateOf("daily") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    var histories by remember { mutableStateOf<Map<String,List<GoalProgressEntry>>>(emptyMap()) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    LaunchedEffect(token) { runCatching { repo.list(token, "goals") }.onSuccess { items = it }.onFailure { error = it.message ?: "Local storage error" } }
    LaunchedEffect(token, items.map { it.id }) { if (items.isNotEmpty()) { val loaded=mutableMapOf<String,List<GoalProgressEntry>>(); items.forEach { goal -> runCatching { repo.listProgress(token,goal.id) }.onSuccess { loaded[goal.id]=sortGoalProgressEntries(it) }.onFailure { error=it.message ?: "API error" } }; histories=loaded } }
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Text(label("أهدافك التي اخترتها", "Goals you choose", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Text(label("أهداف شخصية للعافية وليست توصيات طبية. اختر هدفك وقيمته بنفسك.", "Personal wellness goals, not medical recommendations. You choose the goal and target.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(title, { title = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("اسم الهدف", "Goal title", language)) }, singleLine = true)
        Text(label("نوع الهدف", "Goal type", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("activity" to label("النشاط", "Activity", language), "hydration" to label("الترطيب", "Hydration", language), "sleep" to label("النوم", "Sleep", language), "nutrition" to label("التغذية", "Nutrition", language), "mindfulness" to label("الاسترخاء", "Mindfulness", language), "other" to label("أخرى", "Other", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(goalType == v, { goalType = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(target, { target = it; error = "" }, modifier = Modifier.weight(1f), label = { Text(label("المستهدف", "Target", language)) }, singleLine = true)
            OutlinedTextField(unit, { unit = it; error = "" }, modifier = Modifier.weight(1f), label = { Text(label("الوحدة", "Unit", language)) }, singleLine = true)
        }
        OutlinedTextField(current, { current = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("التقدم الحالي", "Current progress", language)) }, singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) { listOf("daily" to label("يومي", "Daily", language), "weekly" to label("أسبوعي", "Weekly", language), "monthly" to label("شهري", "Monthly", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(frequency == v, { frequency = v }); Text(t, color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp) } } }
        OutlinedTextField(notes, { notes = it }, modifier = Modifier.fillMaxWidth(), label = { Text(label("ملاحظات اختيارية", "Optional notes", language)) }, minLines = 2)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !busy, onClick = {
            val t = target.toDoubleOrNull(); val c = current.toDoubleOrNull()
            if (title.isBlank() || t == null || c == null || unit.isBlank() || t <= 0 || c < 0 || c > t) error = label("تحقق من الاسم والقيم (التقدم بين صفر والمستهدف)", "Check title and values (progress must be between zero and target)", language)
            else { busy = true; scope.launch { runCatching { repo.create(token, "goals", JSONObject().put("title", title.trim()).put("goal_type", goalType).put("target_value", t).put("current_value", c).put("unit", unit.trim()).put("frequency", frequency).put("notes", notes.trim())) }.onSuccess { items = listOf(it) + items; title = ""; current = "0"; notes = ""; reportOperation(true, label("تم حفظ الهدف بنجاح.", "Goal saved successfully.", language)) }.onFailure { error = it.message ?: "API error"; reportOperation(false, error) }; busy = false } }
        }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (busy) label("جارٍ الحفظ…", "Saving…", language) else label("إضافة الهدف", "Add goal", language)) }
        HorizontalDivider()
        Text(label("الأهداف المحفوظة", "Saved goals", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        items.forEach { goal ->
            var progress by remember(goal.id, goal.currentValue) { mutableStateOf(goal.currentValue.toString()) }
            Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(goal.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Text("${goal.currentValue} / ${goal.targetValue} ${goal.unit} · ${goal.frequency}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    GoalProgressChart(histories[goal.id].orEmpty(), language)
                    LinearProgressIndicator(progress = { (goal.currentValue / goal.targetValue).toFloat().coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(progress, { progress = it }, modifier = Modifier.weight(1f), label = { Text(label("تحديث التقدم", "Update progress", language)) }, singleLine = true)
                        Button(enabled = !busy, onClick = { val n = progress.toDoubleOrNull(); if (n == null || n < 0 || n > goal.targetValue) error = label("قيمة غير صالحة", "Invalid progress", language) else { busy = true; scope.launch { runCatching { repo.addProgress(token,goal.id,n,goal.unit) }.onSuccess { entry -> histories=histories + (goal.id to sortGoalProgressEntries(histories[goal.id].orEmpty()+entry)); runCatching { repo.list(token,"goals") }.onSuccess { items=it }; reportOperation(true, label("تم تسجيل التقدم.", "Progress recorded.", language)) }.onFailure { error = it.message ?: "API error"; reportOperation(false, error) }; busy=false } } }) { Text(label("تسجيل", "Record", language)) }
                    }
                }
            }
        }
        if (items.isEmpty() && !busy) Text(label("لا توجد أهداف بعد. أضف هدفك الأول أعلاه.", "No goals yet. Add your first goal above.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}


@Composable
private fun GoalProgressChart(entries: List<GoalProgressEntry>, language: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label("سجل التقدم", "Progress history", language), color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=11.sp)
        if (entries.isEmpty()) Text(label("لا توجد قراءات مسجلة بعد", "No progress entries recorded yet", language), color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=11.sp)
        else {
            val series=entries.takeLast(30); val chartColor=MaterialTheme.colorScheme.primary
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(84.dp)) {
                if(series.size>=2) { val max=series.maxOf { it.value }.coerceAtLeast(1.0); val path=androidx.compose.ui.graphics.Path(); series.forEachIndexed { i,p -> val x=size.width*i/(series.size-1).toFloat(); val y=size.height-(p.value/max).toFloat()*size.height; if(i==0) path.moveTo(x,y) else path.lineTo(x,y) }; drawPath(path,chartColor,style=androidx.compose.ui.graphics.drawscope.Stroke(width=3.dp.toPx())); series.forEachIndexed { i,p -> val x=size.width*i/(series.size-1).toFloat(); val y=size.height-(p.value/max).toFloat()*size.height; drawCircle(chartColor,3.dp.toPx(),androidx.compose.ui.geometry.Offset(x,y)) } }
                else if(series.size==1) drawCircle(chartColor,5.dp.toPx(),androidx.compose.ui.geometry.Offset(size.width/2,size.height/2))
            }
            Text("${series.size} · ${series.last().value} ${series.last().unit} · ${series.last().recordedAt.take(10)}", color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=10.sp)
        }
    }
}

@Composable
private fun AppointmentWorkflow(language: String, token: String, roles: List<String>) {
    var section by remember { mutableStateOf("personal") }
    val providerAccess = remember(roles) { canManageProviderAppointments(roles) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = section == "personal", onClick = { section = "personal" }, label = { Text(label("مواعيدي", "My appointments", language)) })
            FilterChip(selected = section == "directory", onClick = { section = "directory" }, label = { Text(label("ابحث عن طبيب", "Find a provider", language)) })
            if (providerAccess) FilterChip(selected = section == "provider", onClick = { section = "provider" }, label = { Text(label("إدارة العيادة", "Clinic management", language)) })
        }
        if (section == "personal") PersonalAppointmentWorkflow(language, token)
        else if (section == "provider" && providerAccess) ProviderManagementWorkflow(language, token)
        else ProviderDirectoryWorkflow(language, token)
    }
}

@Composable
private fun ProviderManagementWorkflow(language: String, token: String) {
    val repo = remember { CareRepository() }
    val scope = rememberCoroutineScope()
    val feedback = LocalHealthOperationFeedback.current
    var profile by remember { mutableStateOf(ProviderProfile("", "", "", "", "", "", "in-person")) }
    var bookings by remember { mutableStateOf<List<AppointmentBooking>>(emptyList()) }
    var slots by remember { mutableStateOf<List<AvailabilitySlot>>(emptyList()) }
    var editingSlot by remember { mutableStateOf<AvailabilitySlot?>(null) }
    var blockingSlot by remember { mutableStateOf<AvailabilitySlot?>(null) }
    var editDate by remember { mutableStateOf("") }
    var editStartTime by remember { mutableStateOf("09:00") }
    var editEndTime by remember { mutableStateOf("09:30") }
    var editModes by remember { mutableStateOf(setOf("in-person")) }
    var displayName by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var facility by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var modes by remember { mutableStateOf(setOf("in-person")) }
    var date by remember { mutableStateOf(LocalDate.now().plusDays(1).toString()) }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("09:30") }
    var slotModes by remember { mutableStateOf(setOf("in-person")) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true; error = ""
        runCatching { repo.getClinicianProfile(token) }.onSuccess { p -> profile=p; displayName=p.displayName; specialty=p.specialty; facility=p.facilityName; location=p.location; bio=p.bio; modes=p.visitModes.split(',').filter { it.isNotBlank() }.toSet() }
            .onFailure { if ((it as? com.momken.health.auth.ApiException)?.status != 404) error = it.message ?: "profile_load_failed" }
        if (profile.id.isNotBlank()) {
            val now = OffsetDateTime.now(ZoneId.of("Asia/Aden"))
            runCatching { repo.listClinicianSlots(token, now.minusDays(1).toString(), now.plusDays(90).toString()) }
                .onSuccess { slots=it }
                .onFailure { error = it.message ?: "availability_load_failed" }
        } else slots = emptyList()
        runCatching { repo.listClinicianBookings(token) }.onSuccess { bookings=it }.onFailure { error = it.message ?: "bookings_load_failed" }
        loading = false
    }
    LaunchedEffect(token) { if (token.isNotBlank()) load() }
    fun modeLabel(mode: String) = when(mode) { "video" -> label("مرئي", "Video", language); "phone" -> label("هاتف", "Phone", language); else -> label("حضوري", "In person", language) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(label("إدارة ملف مقدم الرعاية", "Provider workspace", language), color=MaterialTheme.colorScheme.onSurface, fontSize=21.sp, fontWeight=FontWeight.Bold)
            Text(label("حدّث بيانات العيادة، وانشر الأوقات المتاحة، وتابع طلبات المرضى.", "Maintain your clinic profile, publish availability and manage patient requests.", language), color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=12.sp)
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotBlank()) item { Text(error, color=MaterialTheme.colorScheme.error, fontSize=12.sp) }
        item {
            Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text(label("الملف المهني", "Professional profile", language), fontWeight=FontWeight.Bold, color=MaterialTheme.colorScheme.onSurface)
                    OutlinedTextField(displayName,{displayName=it},Modifier.fillMaxWidth(),label={Text(label("اسم الطبيب أو مقدم الخدمة","Doctor / provider name",language))},singleLine=true)
                    OutlinedTextField(specialty,{specialty=it},Modifier.fillMaxWidth(),label={Text(label("التخصص","Specialty",language))},singleLine=true)
                    OutlinedTextField(facility,{facility=it},Modifier.fillMaxWidth(),label={Text(label("اسم العيادة أو المنشأة","Clinic / facility",language))},singleLine=true)
                    OutlinedTextField(location,{location=it},Modifier.fillMaxWidth(),label={Text(label("المدينة والمنطقة","City and area",language))},singleLine=true)
                    OutlinedTextField(bio,{bio=it},Modifier.fillMaxWidth(),label={Text(label("نبذة تعريفية (اختياري)","Short bio (optional)",language))},minLines=2)
                    Text(label("طرق تقديم الخدمة","Visit modes",language),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                    listOf("in-person","video","phone").forEach { mode -> Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(checked=mode in modes,onCheckedChange={checked->modes=if(checked)modes+mode else modes-mode}); Text(modeLabel(mode),color=MaterialTheme.colorScheme.onSurface) } }
                    Button(enabled=!saving && displayName.isNotBlank() && specialty.isNotBlank() && facility.isNotBlank() && location.isNotBlank() && modes.isNotEmpty(),onClick={saving=true;scope.launch { runCatching { repo.saveClinicianProfile(token,ProviderProfile(profile.id,displayName.trim(),specialty.trim(),facility.trim(),location.trim(),bio.trim(),modes.sorted().joinToString(","))) }.onSuccess { profile=it;feedback(true,label("تم حفظ الملف المهني ونشره في الدليل.","Profile saved and published in the directory.",language)) }.onFailure { error=it.message?:"profile_save_failed";feedback(false,error) };saving=false }},modifier=Modifier.fillMaxWidth()) { Text(label("حفظ ونشر الملف","Save and publish profile",language)) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text(label("إضافة وقت متاح","Publish availability",language),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
                    OutlinedTextField(date,{date=it},Modifier.fillMaxWidth(),label={Text(label("التاريخ YYYY-MM-DD","Date YYYY-MM-DD",language))},singleLine=true)
                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedTextField(startTime,{startTime=it},Modifier.weight(1f),label={Text(label("من","Start",language))},singleLine=true); OutlinedTextField(endTime,{endTime=it},Modifier.weight(1f),label={Text(label("إلى","End",language))},singleLine=true) }
                    Text(label("طرق الزيارة لهذا الوقت","Modes for this slot",language),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                    listOf("in-person","video","phone").forEach { mode -> Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(checked=mode in slotModes,onCheckedChange={checked->slotModes=if(checked)slotModes+mode else slotModes-mode}); Text(modeLabel(mode),color=MaterialTheme.colorScheme.onSurface) } }
                    Button(enabled=!saving && slotModes.isNotEmpty() && profile.id.isNotBlank(),onClick={
                        val range=runCatching { val start=OffsetDateTime.parse("${date}T${startTime}:00+03:00"); val end=OffsetDateTime.parse("${date}T${endTime}:00+03:00"); start to end }.getOrNull()
                        if(range==null || !range.second.isAfter(range.first)) { error=label("تحقق من التاريخ والوقت.","Check the date and time.",language) } else { saving=true;scope.launch { runCatching { repo.createClinicianSlot(token,range.first.toString(),range.second.toString(),slotModes.sorted().joinToString(",")) }.onSuccess { feedback(true,label("تم نشر الفترة المتاحة.","Availability published.",language)) }.onFailure { error=it.message?:"availability_create_failed";feedback(false,error) };saving=false } }
                    },modifier=Modifier.fillMaxWidth()) { Text(label("نشر الفترة المتاحة","Publish time slot",language)) }
                    Text(label("يجب حفظ الملف المهني أولاً. لا يمكن نشر فترات تتجاوز طرق الخدمة المحددة في الملف.","Save the profile first. A slot cannot offer modes not enabled in the profile.",language),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
                Text(label("جدول العيادة","Clinic schedule",language),fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
                Text("${slots.size}", color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=12.sp)
            }
        }
        if (!loading && slots.isEmpty() && profile.id.isNotBlank()) item {
            EmptyCareState(label("لا توجد فترات منشورة","No published time slots",language),label("ستظهر هنا الفترات المتاحة والمحجوزة والمحجوبة خلال التسعين يوماً القادمة.","Available, booked and blocked slots for the next 90 days will appear here.",language))
        }
        items(slots, key={"schedule-"+it.id}) { slot ->
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Text(formatAppointmentTime(slot.startsAt,language)+" – "+runCatching { formatAppointmentTime(slot.endsAt,language) }.getOrDefault(slot.endsAt),fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface)
                    Text(slot.visitModes.split(',').map { modeLabel(it.trim()) }.joinToString(" · "),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                    Text(when(slot.status) { "booked" -> label("محجوز بطلب مريض","Booked by a patient",language); "blocked" -> label("محجوب","Blocked",language); else -> label("متاح للحجز","Available for booking",language) },color=if(slot.status=="available") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,fontWeight=FontWeight.SemiBold,fontSize=12.sp)
                    if (slot.status == "available") Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick={
                            val start=runCatching { OffsetDateTime.parse(slot.startsAt).atZoneSameInstant(ZoneId.of("Asia/Aden")) }.getOrNull()
                            val end=runCatching { OffsetDateTime.parse(slot.endsAt).atZoneSameInstant(ZoneId.of("Asia/Aden")) }.getOrNull()
                            if(start!=null && end!=null) { editDate=start.toLocalDate().toString(); editStartTime=start.toLocalTime().toString().take(5); editEndTime=end.toLocalTime().toString().take(5); editModes=slot.visitModes.split(',').filter { it.isNotBlank() }.toSet(); editingSlot=slot }
                        },modifier=Modifier.weight(1f)) { Text(label("تعديل الفترة","Edit slot",language)) }
                        TextButton(onClick={blockingSlot=slot},modifier=Modifier.weight(1f)) { Text(label("حجب","Block",language),color=MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        item { Text(label("طلبات الحجز الواردة","Incoming booking requests",language),fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface) }
        if (!loading && bookings.isEmpty()) item { EmptyCareState(label("لا توجد طلبات حتى الآن","No booking requests yet",language),label("ستظهر هنا الطلبات التي يرسلها المرضى عند اختيار أحد أوقاتك.","Patient requests will appear here when they book an available slot.",language)) }
        items(bookings,key={it.id}) { booking ->
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(formatAppointmentTime(booking.startsAt,language),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
                    Text("${label("نوع الزيارة","Visit",language)}: ${booking.visitType} · ${modeLabel(booking.visitMode)}",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                    Text(bookingStatusLabel(booking.status,language),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold,fontSize=12.sp)
                    if(booking.notes.isNotBlank()) Text(booking.notes,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                    if(booking.status=="requested") Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        Button(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.updateClinicianBooking(token,booking.id,"confirmed") }.onSuccess { load();feedback(true,label("تم تأكيد الموعد.","Appointment confirmed.",language)) }.onFailure { error=it.message?:"booking_update_failed" };saving=false }},modifier=Modifier.weight(1f)) { Text(label("تأكيد","Confirm",language)) }
                        OutlinedButton(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.updateClinicianBooking(token,booking.id,"rejected") }.onSuccess { load();feedback(true,label("تم رفض الطلب.","Request declined.",language)) }.onFailure { error=it.message?:"booking_update_failed" };saving=false }},modifier=Modifier.weight(1f)) { Text(label("رفض","Decline",language)) }
                    }
                    if(booking.status=="confirmed") {
                        OutlinedButton(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.updateClinicianBooking(token,booking.id,"cancelled") }.onSuccess { load();feedback(true,label("تم إلغاء الموعد.","Appointment cancelled.",language)) }.onFailure { error=it.message?:"booking_update_failed" };saving=false }},modifier=Modifier.fillMaxWidth()) { Text(label("إلغاء الموعد","Cancel appointment",language)) }
                        if (canRecordAppointmentOutcome(booking.status, booking.endsAt)) {
                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.updateClinicianBooking(token,booking.id,"completed") }.onSuccess { load();feedback(true,label("تم إكمال الموعد.","Appointment completed.",language)) }.onFailure { error=it.message?:"booking_update_failed" };saving=false }},modifier=Modifier.weight(1f)) { Text(label("مكتمل","Completed",language)) }
                                OutlinedButton(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.updateClinicianBooking(token,booking.id,"no_show") }.onSuccess { load();feedback(true,label("تم تسجيل عدم الحضور.","Patient marked as no-show.",language)) }.onFailure { error=it.message?:"booking_update_failed" };saving=false }},modifier=Modifier.weight(1f)) { Text(label("لم يحضر","No-show",language)) }
                            }
                        } else {
                            Text(label("يمكن تسجيل الإكمال أو عدم الحضور بعد انتهاء الموعد.","Completion or no-show can be recorded after the appointment ends.",language),color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=11.sp)
                        }
                    }
                }
            }
        }
        item { OutlinedButton(onClick={scope.launch { load() }},modifier=Modifier.fillMaxWidth()) { Text(label("تحديث البيانات","Refresh",language)) } }
    }
    editingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest={editingSlot=null},
            title={Text(label("تعديل الفترة المتاحة","Edit availability",language))},
            text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(editDate,{editDate=it},label={Text(label("التاريخ YYYY-MM-DD","Date YYYY-MM-DD",language))},singleLine=true)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(editStartTime,{editStartTime=it},Modifier.weight(1f),label={Text(label("من","Start",language))},singleLine=true)
                    OutlinedTextField(editEndTime,{editEndTime=it},Modifier.weight(1f),label={Text(label("إلى","End",language))},singleLine=true)
                }
                listOf("in-person","video","phone").filter { it in modes }.forEach { mode ->
                    Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(checked=mode in editModes,onCheckedChange={checked->editModes=if(checked)editModes+mode else editModes-mode}); Text(modeLabel(mode),color=MaterialTheme.colorScheme.onSurface) }
                }
            }},
            confirmButton={TextButton(enabled=editModes.isNotEmpty() && !saving,onClick={
                val range=runCatching { OffsetDateTime.parse("${editDate}T${editStartTime}:00+03:00") to OffsetDateTime.parse("${editDate}T${editEndTime}:00+03:00") }.getOrNull()
                if(range==null || !range.second.isAfter(range.first)) error=label("تحقق من التاريخ والوقت.","Check the date and time.",language)
                else { saving=true; scope.launch { runCatching { repo.updateClinicianSlot(token,slot.id,range.first.toString(),range.second.toString(),editModes.sorted().joinToString(",")) }.onSuccess { editingSlot=null;load();feedback(true,label("تم تحديث الفترة.","Availability updated.",language)) }.onFailure { error=it.message?:"availability_update_failed";feedback(false,error) };saving=false } }
            }) { Text(label("حفظ التعديلات","Save changes",language)) }},
            dismissButton={TextButton(onClick={editingSlot=null}) { Text(label("إلغاء","Cancel",language)) }}
        )
    }
    blockingSlot?.let { slot ->
        AlertDialog(
            onDismissRequest={blockingSlot=null},
            title={Text(label("حجب الفترة؟","Block this slot?",language))},
            text={Text(label("لن يستطيع المرضى إرسال طلب حجز لهذه الفترة بعد حجبها.","Patients will no longer be able to request this time slot.",language))},
            confirmButton={TextButton(enabled=!saving,onClick={saving=true;scope.launch { runCatching { repo.blockClinicianSlot(token,slot.id) }.onSuccess { blockingSlot=null;load();feedback(true,label("تم حجب الفترة.","Slot blocked.",language)) }.onFailure { error=it.message?:"availability_block_failed";feedback(false,error) };saving=false }}) { Text(label("تأكيد الحجب","Confirm block",language),color=MaterialTheme.colorScheme.error) }},
            dismissButton={TextButton(onClick={blockingSlot=null}) { Text(label("إلغاء","Cancel",language)) }}
        )
    }
}

@Composable
private fun ProviderDirectoryWorkflow(language: String, token: String) {
    val repo = remember { CareRepository() }
    val scope = rememberCoroutineScope()
    val reportOperation = LocalHealthOperationFeedback.current
    var providers by remember { mutableStateOf<List<ProviderProfile>>(emptyList()) }
    var bookings by remember { mutableStateOf<List<AppointmentBooking>>(emptyList()) }
    var slots by remember { mutableStateOf<List<AvailabilitySlot>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var selectedProvider by remember { mutableStateOf<ProviderProfile?>(null) }
    var selectedSlot by remember { mutableStateOf<AvailabilitySlot?>(null) }
    var visitType by remember { mutableStateOf("consultation") }
    var visitMode by remember { mutableStateOf("in-person") }
    var notes by remember { mutableStateOf("") }
    var showRequests by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    suspend fun loadProviders() {
        loading = true; error = ""
        runCatching { repo.searchProviders(token, query.trim(), location.trim()) }
            .onSuccess { providers = it; selectedProvider = null; slots = emptyList() }
            .onFailure { error = it.message ?: "request_failed" }
        loading = false
    }
    suspend fun loadBookings() {
        loading = true; error = ""
        runCatching { repo.listBookings(token) }.onSuccess { bookings = it }.onFailure { error = it.message ?: "request_failed" }
        loading = false
    }
    // Provider lookup is user-initiated; opening this screen performs no backend request.
    LaunchedEffect(selectedProvider?.id, token) {
        val provider = selectedProvider ?: return@LaunchedEffect
        val from = Instant.now().toString()
        val to = Instant.now().plusSeconds(30L * 24 * 60 * 60).toString()
        loading = true; error = ""
        runCatching { repo.listProviderSlots(token, provider.id, from, to) }
            .onSuccess { slots = it }
            .onFailure { error = it.message ?: "availability_load_failed" }
        loading = false
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(label("دليل مقدمي الرعاية", "Care provider directory", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label("ابحث عن طبيب أو عيادة، ثم اختر فترة متاحة وأرسل طلب حجز.", "Find a doctor or clinic, choose an available slot and send a booking request.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !showRequests, onClick = { showRequests = false }, label = { Text(label("البحث", "Search", language)) })
                FilterChip(selected = showRequests, onClick = { showRequests = true; scope.launch { loadBookings() } }, label = { Text(label("طلبات الحجز", "Booking requests", language)) })
            }
        }
        if (showRequests) {
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error) }
            if (!loading && bookings.isEmpty() && error.isBlank()) item { EmptyCareState(label("لا توجد طلبات حجز بعد", "No booking requests yet", language), label("ابحث عن طبيب واختر موعداً متاحاً.", "Find a provider and choose an available appointment.", language)) }
            items(bookings, key = { it.id }) { booking ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(booking.providerName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text("${booking.specialty} · ${booking.facilityName}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(formatAppointmentTime(booking.startsAt, language), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text(bookingStatusLabel(booking.status, language), color = if (booking.status == "confirmed") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        if (booking.status == "requested" || booking.status == "confirmed") TextButton(onClick = { scope.launch { runCatching { repo.cancelBooking(token, booking.id) }.onSuccess { loadBookings(); reportOperation(true, label("تم إلغاء طلب الحجز.", "Booking cancelled.", language)) }.onFailure { error = it.message ?: "request_failed" } } }) { Text(label("إلغاء الطلب", "Cancel request", language)) }
                    }
                }
            }
        } else {
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text(label("اسم الطبيب أو التخصص أو العيادة", "Doctor, specialty or clinic", language)) }, singleLine = true, shape = RoundedCornerShape(15.dp))
                OutlinedTextField(location, { location = it }, Modifier.fillMaxWidth(), label = { Text(label("المدينة أو المنطقة", "City or area", language)) }, singleLine = true, shape = RoundedCornerShape(15.dp))
                Button(onClick = { scope.launch { loadProviders() } }, enabled = !loading && token.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(label("بحث", "Search", language)) }
            }
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
            if (!loading && providers.isEmpty() && error.isBlank()) item { EmptyCareState(label("لا يوجد مقدمو رعاية منشورون حالياً", "No published providers yet", language), label("سيظهر الأطباء والعيادات بعد اعتماد ملفاتهم وإضافة أوقات التوفر.", "Doctors and clinics will appear after their profiles are approved and availability is added.", language)) }
            items(providers, key = { it.id }) { provider ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(provider.displayName, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                        Text(provider.specialty, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                        Text(provider.facilityName, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Text(provider.location, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (provider.bio.isNotBlank()) Text(provider.bio, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        OutlinedButton(onClick = { selectedProvider = if (selectedProvider?.id == provider.id) null else provider; slots = emptyList() }, modifier = Modifier.fillMaxWidth()) { Text(if (selectedProvider?.id == provider.id) label("إخفاء الأوقات", "Hide times", language) else label("عرض الأوقات المتاحة", "View available times", language)) }
                        if (selectedProvider?.id == provider.id) {
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (slots.isEmpty() && !loading && error.isBlank()) Text(label("لا توجد فترات متاحة خلال الثلاثين يوماً القادمة.", "No available slots in the next 30 days.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            slots.forEach { slot ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(formatAppointmentTime(slot.startsAt, language), color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp)
                                        Text(slot.visitModes.replace("in-person", label("حضوري", "In person", language)).replace("video", label("مرئي", "Video", language)).replace("phone", label("هاتف", "Phone", language)), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                    Button(onClick = { selectedSlot = slot; visitMode = slot.visitModes.split(',').firstOrNull()?.trim().orEmpty().ifBlank { "in-person" } }) { Text(label("احجز", "Book", language)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (selectedSlot != null) HealthModalSheet(label("إرسال طلب حجز", "Send booking request", language), onDismiss = { selectedSlot = null }) {
        Text(formatAppointmentTime(selectedSlot!!.startsAt, language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        Text(label("نوع الزيارة", "Visit type", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("consultation" to label("استشارة", "Consultation", language), "follow-up" to label("متابعة", "Follow-up", language), "checkup" to label("فحص عام", "General check-up", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(visitType == v, { visitType = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        Text(label("طريقة الزيارة", "Visit mode", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        selectedSlot!!.visitModes.split(',').map { it.trim() }.filter { it.isNotBlank() }.forEach { mode -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(visitMode == mode, { visitMode = mode }); Text(when(mode) { "video" -> label("مرئي", "Video", language); "phone" -> label("هاتف", "Phone", language); else -> label("حضوري", "In person", language) }, color = MaterialTheme.colorScheme.onSurface) } }
        OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text(label("ملاحظات للعيادة (اختياري)", "Notes for provider (optional)", language)) }, minLines = 2, shape = RoundedCornerShape(15.dp))
        Text(label("سيُرسل طلبك إلى مقدم الرعاية. لا يصبح الموعد مؤكداً حتى يقبله.", "Your request will be sent to the provider. It is not confirmed until accepted.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        Button(enabled = !saving, onClick = { val slot = selectedSlot ?: return@Button; saving = true; scope.launch { runCatching { repo.requestBooking(token, slot.id, visitType, visitMode, notes.trim()) }.onSuccess { selectedSlot = null; showRequests = true; loadBookings(); reportOperation(true, label("تم إرسال طلب الحجز بنجاح.", "Booking request sent.", language)) }.onFailure { error = it.message ?: "request_failed"; reportOperation(false, error) }; saving = false } }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) label("جارٍ الإرسال…", "Sending…", language) else label("إرسال طلب الحجز", "Send booking request", language)) }
    }
}

private fun formatAppointmentTime(value: String, language: String): String = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("Asia/Aden")).format(DateTimeFormatter.ofPattern(if (language == "ar") "yyyy/MM/dd · HH:mm" else "EEE, dd MMM · HH:mm", java.util.Locale(if (language == "ar") "ar" else "en")))
}.getOrDefault(value)

private fun bookingStatusLabel(status: String, language: String): String = when(status) {
    "requested" -> label("بانتظار تأكيد العيادة", "Awaiting provider confirmation", language)
    "confirmed" -> label("مؤكد", "Confirmed", language)
    "rejected" -> label("مرفوض", "Declined", language)
    "cancelled" -> label("ملغى", "Cancelled", language)
    "completed" -> label("مكتمل", "Completed", language)
    "no_show" -> label("لم يحضر المريض", "Patient did not attend", language)
    else -> status
}

@Composable
private fun PersonalAppointmentWorkflow(language: String, token: String) {
    val reportOperation = LocalHealthOperationFeedback.current
    var date by remember { mutableStateOf(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Aden")).plusDays(1).toString()) }
    var time by remember { mutableStateOf("09:00") }; var type by remember { mutableStateOf("follow-up") }
    var providerName by remember { mutableStateOf("") }; var providerSpecialty by remember { mutableStateOf("") }; var facilityName by remember { mutableStateOf("") }; var location by remember { mutableStateOf("") }; var visitMode by remember { mutableStateOf("in-person") }
    var error by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }; var showAdd by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    var selectedBucket by remember { mutableStateOf(AppointmentBucket.UPCOMING) }
    val visibleItems = remember(items, selectedBucket) { filterAppointments(items, selectedBucket) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    LaunchedEffect(token) { loading = true; runCatching { repo.list(token, "appointments") }.onSuccess { items = it }.onFailure { error = it.message ?: "Local storage error" }; loading = false }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text(label("مواعيدك الطبية", "Your appointments", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(label("تابع مواعيدك القادمة وسجلك السابق وحالات الإلغاء.", "Track upcoming visits, past appointments and cancellations.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    listOf(AppointmentBucket.UPCOMING to label("القادمة", "Upcoming", language), AppointmentBucket.PAST to label("السابقة", "Past", language), AppointmentBucket.CANCELLED to label("الملغاة", "Cancelled", language)).forEach { (bucket, title) ->
                        FilterChip(selected = selectedBucket == bucket, onClick = { selectedBucket = bucket }, label = { Text("$title · ${filterAppointments(items, bucket).size}") })
                    }
                }
            }
            when (careListLoadState(loading, error.isNotBlank(), visibleItems.size)) {
                CareListLoadState.LOADING -> item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary) }
                CareListLoadState.ERROR -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label("تعذر تحميل المواعيد. تحقق من الاتصال ثم أعد المحاولة.", "Couldn't load appointments. Check your connection and try again.", language), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
                        OutlinedButton(onClick = { scope.launch { loading = true; error = ""; runCatching { repo.list(token, "appointments") }.onSuccess { items = it }.onFailure { error = it.message ?: "API error" }; loading = false } }) { Text(label("إعادة المحاولة", "Retry", language)) }
                    }
                }
                CareListLoadState.EMPTY -> item {
                    val emptyTitle = when (selectedBucket) { AppointmentBucket.UPCOMING -> label("لا توجد مواعيد قادمة", "No upcoming appointments", language); AppointmentBucket.PAST -> label("لا توجد زيارات سابقة", "No past visits", language); AppointmentBucket.CANCELLED -> label("لا توجد مواعيد ملغاة", "No cancelled appointments", language) }
                    EmptyCareState(emptyTitle, label("يمكنك إضافة موعد جديد وسيظهر هنا بعد حفظه.", "Add an appointment and it will appear here after saving.", language))
                }
                CareListLoadState.CONTENT -> item { CareItemList("appointments", language, token, visibleItems) { changed -> items = items.filterNot { old -> visibleItems.any { it.id == old.id } } + changed } }
            }
        }
        ExtendedFloatingActionButton(onClick = { error = ""; showAdd = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp), icon = { Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold) }, text = { Text(label("إضافة موعد جديد", "Add appointment", language)) }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
    }
    if (showAdd) HealthModalSheet(label("موعد جديد", "New appointment", language), onDismiss = { showAdd = false }) {
        Text(label("سيُحفظ الموعد على هذا الجهاز.", "Your appointment will be saved on this device.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(date, { date = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("التاريخ (YYYY-MM-DD)", "Date (YYYY-MM-DD)", language)) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        OutlinedTextField(time, { time = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("الوقت (24 ساعة)", "Time (24-hour)", language)) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Text(label("نوع الزيارة", "Visit type", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("consultation" to label("استشارة", "Consultation", language), "follow-up" to label("متابعة", "Follow-up", language), "checkup" to label("فحص عام", "General check-up", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(type == v, { type = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(label("بيانات الطبيب والعيادة (اختيارية)", "Doctor and clinic details (optional)", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(providerName,{providerName=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("اسم الطبيب","Doctor name",language))},singleLine=true,shape=RoundedCornerShape(16.dp))
        OutlinedTextField(providerSpecialty,{providerSpecialty=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("التخصص","Specialty",language))},singleLine=true,shape=RoundedCornerShape(16.dp))
        OutlinedTextField(facilityName,{facilityName=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("اسم العيادة أو المركز","Clinic or facility",language))},singleLine=true,shape=RoundedCornerShape(16.dp))
        OutlinedTextField(location,{location=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("العنوان أو الموقع","Address or location",language))},singleLine=true,shape=RoundedCornerShape(16.dp))
        Text(label("طريقة الزيارة", "Visit mode", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("in-person" to label("حضوري", "In person", language), "video" to label("مرئي", "Video", language), "phone" to label("هاتف", "Phone", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(visitMode == v, { visitMode = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        Text(label("هذه البيانات لا تعني أن الموعد محجوز لدى العيادة. تحقق من توفر الموعد مع مقدم الخدمة.", "These details do not mean the clinic has booked the visit. Verify availability with the provider.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !saving, onClick = { val draft = AppointmentDraft(date.trim(), time.trim(), type, providerName.trim(), providerSpecialty.trim(), facilityName.trim(), location.trim(), visitMode); if (!draft.isValid()) error = label("تحقق من التاريخ والوقت وبيانات الموعد.", "Check the date, time and appointment details.", language) else { saving = true; error = ""; scope.launch { runCatching { repo.create(token, "appointments", JSONObject().put("title", label("موعد طبي", "Medical appointment", language)).put("starts_at", "${date}T${time}:00+03:00").put("visit_type", type).put("provider_name",providerName.trim()).put("provider_specialty",providerSpecialty.trim()).put("facility_name",facilityName.trim()).put("location",location.trim()).put("visit_mode",visitMode)) }.onSuccess { items = listOf(it) + items; showAdd = false; selectedBucket = AppointmentBucket.UPCOMING; reportOperation(true, label("تم حفظ الموعد في سجلك.", "Appointment saved to your record.", language)) }.onFailure { error = it.message ?: "API error"; reportOperation(false, error) }; saving = false } } }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ الموعد", "Save appointment", language)) }
    }
}

@Composable
private fun MedicationWorkflow(language: String, token: String) {
    val reportOperation = LocalHealthOperationFeedback.current
    var name by remember { mutableStateOf("") }; var dose by remember { mutableStateOf("") }; var frequency by remember { mutableStateOf("daily") }
    var reminderTime by remember { mutableStateOf("09:00") }; var photoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var error by remember { mutableStateOf("") }; var saving by remember { mutableStateOf(false) }; var loading by remember { mutableStateOf(false) }; var showAdd by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }; var bucket by remember { mutableStateOf(MedicationListBucket.CURRENT) }
    var suggestions by remember { mutableStateOf<List<DrugProduct>>(emptyList()) }; var selectedDrug by remember { mutableStateOf<DrugProduct?>(null) }; var searching by remember { mutableStateOf(false) }
    val repo = remember { CareRepository() }; val drugRepo = remember { DrugRepository() }; val scope = rememberCoroutineScope(); val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> photoUri = uri }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(token) { loading = true; runCatching { repo.list(token, "medications") }.onSuccess { items = it }.onFailure { error = it.message ?: "Local storage error" }; loading = false }
    var query by remember { mutableStateOf("") }
    fun searchDrugCatalog() {
        if (query.trim().length < 3 || token.isBlank()) return
        scope.launch {
            searching = true
            runCatching { drugRepo.search(token, query.trim()) }.onSuccess { suggestions = it }.onFailure { suggestions = emptyList() }
            searching = false
        }
    }
    val visibleItems = items.filter { medicationListBucket(it.status) == bucket }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 104.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Text(label("أدويتك", "Your medications", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold); Text(label("تابع أدويتك الحالية وسجلات العلاج السابقة.", "Track current medicines and previous treatment records.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
            item { SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(bucket == MedicationListBucket.CURRENT, onClick = { bucket = MedicationListBucket.CURRENT }, modifier = Modifier.heightIn(min = 48.dp), shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(label("الحالية", "Current", language)) }
                SegmentedButton(bucket == MedicationListBucket.PREVIOUS, onClick = { bucket = MedicationListBucket.PREVIOUS }, modifier = Modifier.heightIn(min = 48.dp), shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(label("السابقة / المنتهية", "Previous / ended", language)) }
            } }
            when (careListLoadState(loading, error.isNotBlank(), visibleItems.size)) {
                CareListLoadState.LOADING -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                CareListLoadState.ERROR -> item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(label("تعذر تحميل الأدوية. تحقق من الاتصال ثم أعد المحاولة.", "Couldn't load medications. Check your connection and try again.", language), color = MaterialTheme.colorScheme.error, fontSize = 13.sp); OutlinedButton(onClick = { scope.launch { loading = true; error = ""; runCatching { repo.list(token, "medications") }.onSuccess { items = it }.onFailure { error = it.message ?: "API error" }; loading = false } }) { Text(label("إعادة المحاولة", "Retry", language)) } } }
                CareListLoadState.EMPTY -> item { EmptyCareState(if (bucket == MedicationListBucket.CURRENT) label("لا توجد أدوية حالية", "No current medications", language) else label("لا توجد أدوية سابقة", "No previous medications", language), if (bucket == MedicationListBucket.CURRENT) label("أضف الدواء الذي وصفه لك الطبيب ليظهر هنا.", "Add a medicine prescribed to you and it will appear here.", language) else label("ستظهر هنا الأدوية المنتهية أو المتوقفة.", "Ended or discontinued medicines will appear here.", language)) }
                CareListLoadState.CONTENT -> item { CareItemList("medications", language, token, visibleItems) { updated -> items = items.filterNot { old -> visibleItems.any { it.id == old.id } } + updated } }
            }
        }
        ExtendedFloatingActionButton(onClick = { name = ""; dose = ""; query = ""; suggestions = emptyList(); selectedDrug = null; photoUri = null; error = ""; reminderTime = "09:00"; showAdd = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp), icon = { Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold) }, text = { Text(label("إضافة دواء", "Add medication", language)) }, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
    }
    if (showAdd) HealthModalSheet(label("إضافة دواء جديد", "Add medication", language), onDismiss = { showAdd = false }) {
        Text(label("اكتب اسم الدواء يدويًا، أو اطلب البحث في الدليل الدوائي عبر الإنترنت.", "Enter the medication name locally, or explicitly search the online drug catalogue.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        OutlinedTextField(value = name, onValueChange = { name = it; query = it; selectedDrug = null }, modifier = Modifier.fillMaxWidth(), label = { Text(label("اسم الدواء", "Medication name", language)) }, singleLine = true, shape = RoundedCornerShape(16.dp), trailingIcon = {
            IconButton(onClick = { GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E).enableAutoZoom().build()).startScan().addOnSuccessListener { result ->
                val code = normalizeDrugBarcode(result.rawValue.orEmpty())
                if (isValidDrugBarcode(code)) scope.launch { searching = true; runCatching { drugRepo.barcode(token, code) }.onSuccess { product -> selectedDrug = product; name = if (language == "ar") product.brandAr.ifBlank { product.brandEn } else product.brandEn; query = name; if (dose.isBlank()) dose = product.strength }.onFailure { error = label("لم يُعثر على الدواء؛ يمكنك كتابة اسمه يدوياً.", "Medicine not found; you can type its name manually.", language) }; searching = false }
                else error = label("الباركود غير صالح.", "Invalid barcode.", language)
            }.addOnFailureListener { error = label("تعذر تشغيل ماسح الباركود.", "Could not start the barcode scanner.", language) } }) { Icon(Icons.Default.QrCodeScanner, contentDescription = label("مسح الباركود", "Scan barcode", language), tint = MaterialTheme.colorScheme.primary) }
        })
        OutlinedButton(onClick = { searchDrugCatalog() }, enabled = token.isNotBlank() && query.trim().length >= 3 && !searching, modifier = Modifier.fillMaxWidth()) {
            Text(label("البحث في الدليل الدوائي عبر الإنترنت", "Search online drug catalogue", language))
        }
        if (searching) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (suggestions.isNotEmpty()) Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Column {
                suggestions.take(6).forEach { product ->
                    Column(Modifier.fillMaxWidth().clickable { selectedDrug = product; name = if (language == "ar") product.brandAr.ifBlank { product.brandEn } else product.brandEn; query = name; if (dose.isBlank()) dose = product.strength; suggestions = emptyList() }.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(if (language == "ar") product.brandAr.ifBlank { product.brandEn } else product.brandEn, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                        Text(if (language == "ar") product.genericAr.ifBlank { product.genericEn } else product.genericEn, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text("${product.strength} · ${product.form}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    if (product != suggestions.last()) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
        if (suggestions.isEmpty() && !searching) Text(label("يمكنك المتابعة باسم الدواء الذي أدخلته دون بحث عبر الإنترنت.", "You can continue with the entered medicine name without an online search.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        OutlinedTextField(dose, { dose = it }, modifier = Modifier.fillMaxWidth(), label = { Text(label("الجرعة كما وصفها الطبيب", "Dose as prescribed", language)) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        Text(label("التكرار", "Frequency", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
        listOf("daily" to label("يومياً", "Daily", language), "twice" to label("مرتين يومياً", "Twice daily", language), "as-needed" to label("عند الحاجة", "As needed", language)).forEach { (v,t) -> Row(verticalAlignment = Alignment.CenterVertically) { RadioButton(frequency == v, { frequency = v }); Text(t, color = MaterialTheme.colorScheme.onSurface) } }
        OutlinedTextField(reminderTime, { reminderTime = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text(label("وقت التذكير (24 ساعة)", "Reminder time (24-hour)", language)) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        OutlinedButton(onClick = { photoPicker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)) {
            Icon(Icons.Default.AddAPhoto, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(if (photoUri == null) label("إضافة صورة الدواء", "Add medication photo", language) else label("تم اختيار صورة الدواء", "Medication photo selected", language))
        }
        photoUri?.let { uri ->
            val previewBitmap by produceState<android.graphics.Bitmap?>(null, uri) {
                value = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream) }.getOrNull()
                }
            }
            val preview = remember(previewBitmap) { previewBitmap?.asImageBitmap() }
            if (preview != null) Image(preview, contentDescription = label("معاينة صورة الدواء", "Medication photo preview", language), modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp))
            Text(label("ستُحفظ الصورة مشفرة على هذا الجهاز فقط.", "The photo is encrypted and stored on this device only.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        Button(enabled = !saving, onClick = {
            if (name.isBlank() || dose.isBlank()) error = label("أدخل اسم الدواء والجرعة", "Enter medication name and dose", language)
            else {
                val dueAt = if (frequency == "as-needed") null else nextMedicationReminderIso(reminderTime)
                if (frequency != "as-needed" && dueAt == null) error = label("أدخل وقتاً صحيحاً مثل 09:00", "Enter a valid time such as 09:00", language)
                else {
                    saving = true; error = ""
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    scope.launch {
                        runCatching { repo.create(token, "medications", JSONObject().put("title", name.trim()).put("medication_name", name.trim()).put("dose", dose.trim()).put("frequency", frequency).put("status", "active").put("due_at", dueAt ?: JSONObject.NULL).put("notes", selectedDrug?.let { "catalog_id=${it.id}; source=${it.source}" } ?: "")) }
                            .onSuccess { item ->
                                items = listOf(item) + items; bucket = MedicationListBucket.CURRENT
                                val attachmentId = photoUri?.let { MedicationLocalStore.savePhoto(context, item.id, it) }
                                if (!attachmentId.isNullOrBlank()) MedicationLocalStore.rememberPhoto(context, item.id, attachmentId)
                                if (dueAt != null) com.momken.health.notifications.ReminderScheduler.scheduleMedicationDaily(context, item.id, item.medicationName.ifBlank { item.title }, item.dueAt.ifBlank { dueAt }, null, language)
                                showAdd = false
                                reportOperation(true, label("تم حفظ الدواء بنجاح.", "Medication saved successfully.", language))
                            }.onFailure { error = it.message ?: "API error"; reportOperation(false, error) }
                        saving = false
                    }
                }
            }
        }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ الدواء", "Save medication", language)) }
    }
}

@Composable
private fun EmptyCareState(title: String, description: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(22.dp), tonalElevation = 0.dp) { Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) } }
}

@Composable
private fun MeasurementReminderWorkflow(featureId: String, language: String, token: String) {
    val reportOperation = LocalHealthOperationFeedback.current
    val measurements = featureId == "vitals"; val kind = if (measurements) "measurements" else "reminders"
    var title by remember { mutableStateOf("") }; var metric by remember { mutableStateOf("weight_kg") }; var value by remember { mutableStateOf("") }; var unit by remember { mutableStateOf("kg") }; var due by remember { mutableStateOf(java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Aden")).plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0).toString()) }
    var error by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }; var items by remember { mutableStateOf<List<CareItem>>(emptyList()) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(token, kind) { loading = true; runCatching { repo.list(token, kind) }.onSuccess { synced -> items = synced; if (kind == "reminders") synced.filter { it.status == "active" && it.dueAt.isNotBlank() }.forEach { ReminderScheduler.schedule(context, it.id, it.title, it.dueAt) } }.onFailure { error = it.message ?: "Local storage error" }; loading = false }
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
        Button(enabled = !saving, onClick = { val payload = if (measurements) JSONObject().put("title", metric).put("metric", metric).put("value", value.toDoubleOrNull() ?: 0.0).put("unit", unit).put("source", "manual") else JSONObject().put("title", title.trim()).put("due_at", due); if ((measurements && value.toDoubleOrNull() == null) || (!measurements && title.isBlank())) error = label("تحقق من البيانات المدخلة", "Check the entered data", language) else { if (!measurements && Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS); saving = true; error = ""; scope.launch { runCatching { repo.create(token, kind, payload) }.onSuccess { saved -> items = listOf(saved) + items; if (!measurements) ReminderScheduler.schedule(context, saved.id, saved.title, saved.dueAt); title = ""; value = ""; reportOperation(true, if (measurements) label("تم حفظ القياس.", "Measurement saved.", language) else label("تم حفظ التذكير.", "Reminder saved.", language)) }.onFailure { error = it.message ?: "API error"; reportOperation(false, error) }; saving = false } } }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (saving) label("جارٍ الحفظ…", "Saving…", language) else label("حفظ", "Save", language)) }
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
    val reportOperation = LocalHealthOperationFeedback.current
    var selected by remember { mutableStateOf<CareItem?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var itemStatus by remember { mutableStateOf("active") }
    var appointmentDate by remember { mutableStateOf("") }
    var appointmentTime by remember { mutableStateOf("09:00") }
    var providerName by remember { mutableStateOf("") }; var providerSpecialty by remember { mutableStateOf("") }; var facilityName by remember { mutableStateOf("") }; var location by remember { mutableStateOf("") }; var visitMode by remember { mutableStateOf("in-person") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val repo = remember { CareRepository() }; val scope = rememberCoroutineScope(); val context = LocalContext.current
    items.forEach { item ->
        var takenToday by remember(item.id) { mutableStateOf(MedicationLocalStore.wasTaken(context, item.id)) }
        val photoBitmap by produceState<android.graphics.Bitmap?>(null, item.id, kind) {
            value = if (kind == "medications") withContext(Dispatchers.IO) {
                MedicationLocalStore.photoBytes(context, item.id)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            } else null
        }
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), shadowElevation = 1.dp) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                    if (photoBitmap != null) {
                        val bitmap = remember(photoBitmap) { photoBitmap?.asImageBitmap() }
                        if (bitmap != null) Image(bitmap, contentDescription = label("صورة الدواء", "Medication photo", language), modifier = Modifier.size(62.dp))
                    } else if (kind == "medications") {
                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) { Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) { Text("✚", color = MaterialTheme.colorScheme.primary, fontSize = 28.sp) } }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (kind == "medications") item.medicationName.ifBlank { item.title } else item.title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(when(kind) { "appointments" -> "${item.startsAt} · ${item.visitType}"; "medications" -> "${item.dose} · ${item.frequency}"; "measurements" -> "${item.value} ${item.unit}"; else -> item.dueAt }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        if (kind == "appointments" && (item.providerName.isNotBlank() || item.facilityName.isNotBlank())) Text(listOf(item.providerName, item.providerSpecialty, item.facilityName).filter { it.isNotBlank() }.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        if (kind == "appointments" && item.location.isNotBlank()) Text(item.location, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        if (kind == "appointments") {
                            val statusLabel = when (item.status) { "cancelled" -> label("ملغى", "Cancelled", language); "completed" -> label("مكتمل", "Completed", language); "archived" -> label("مؤرشف", "Archived", language); else -> label("مسجل · بانتظار تأكيد الجهة", "Saved · provider confirmation pending", language) }
                            Text(statusLabel, color = if (item.status == "cancelled") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontSize = 11.sp)
                        }
                        if (kind == "medications") {
                            val nextTime = runCatching { OffsetDateTime.parse(item.dueAt).atZoneSameInstant(ZoneId.of("Asia/Aden")).toLocalTime().toString().take(5) }.getOrNull()
                            Text(if (nextTime != null) label("الموعد القادم $nextTime", "Next reminder $nextTime", language) else label("لا يوجد تذكير مجدول", "No reminder scheduled", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                            Text(if (medicationListBucket(item.status) == MedicationListBucket.CURRENT) label("مستمر", "Ongoing", language) else label("منتهي / سابق", "Ended / previous", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                    }
                    Column {
                        IconButton(onClick = { selected=item; title=if(kind=="medications") item.medicationName.ifBlank { item.title } else item.title; dose=item.dose; itemStatus=item.status; appointmentDate=runCatching { OffsetDateTime.parse(item.startsAt).atZoneSameInstant(ZoneId.of("Asia/Aden")).toLocalDate().toString() }.getOrDefault(""); appointmentTime=runCatching { OffsetDateTime.parse(item.startsAt).atZoneSameInstant(ZoneId.of("Asia/Aden")).toLocalTime().toString().take(5) }.getOrDefault("09:00"); providerName=item.providerName; providerSpecialty=item.providerSpecialty; facilityName=item.facilityName; location=item.location; visitMode=item.visitMode.ifBlank { "in-person" }; error=""; deleting=false }) { Icon(Icons.Default.Edit, contentDescription=label("تعديل","Edit",language), tint=MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton(onClick = { selected=item; deleting=true; error="" }) { Icon(Icons.Default.Delete, contentDescription=label("حذف","Delete",language), tint=MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
                if (kind == "medications" && medicationListBucket(item.status) == MedicationListBucket.CURRENT) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (takenToday) label("تم تسجيل تناول جرعة اليوم", "Today's dose marked as taken", language) else label("لم يتم تسجيل تناول جرعة اليوم", "Today's dose not marked yet", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = { takenToday = !takenToday; MedicationLocalStore.setTaken(context, item.id, takenToday) }) { Text(if (takenToday) label("تراجع", "Undo", language) else label("تم التناول ✓", "Taken ✓", language)) }
                    }
                }
            }
        }
    }
    if (selected != null) HealthModalSheet(if (deleting) label("حذف السجل", "Delete record", language) else label("تعديل السجل", "Edit record", language), onDismiss = { selected=null }) {
        if (deleting) Text(label("هل تريد حذف هذا السجل نهائيًا؟", "Do you want to permanently delete this record?", language), color=MaterialTheme.colorScheme.onSurfaceVariant)
        else {
            OutlinedTextField(title,{title=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("العنوان","Title",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
            if (kind == "appointments") {
                OutlinedTextField(appointmentDate,{appointmentDate=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("تاريخ الزيارة (YYYY-MM-DD)","Visit date (YYYY-MM-DD)",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                OutlinedTextField(appointmentTime,{appointmentTime=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("وقت الزيارة (24 ساعة)","Visit time (24-hour)",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                OutlinedTextField(providerName,{providerName=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("اسم الطبيب","Doctor name",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                OutlinedTextField(providerSpecialty,{providerSpecialty=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("التخصص","Specialty",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                OutlinedTextField(facilityName,{facilityName=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("العيادة أو المركز","Clinic or facility",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                OutlinedTextField(location,{location=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("العنوان أو الموقع","Address or location",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                Text(label("طريقة الزيارة", "Visit mode", language), color=MaterialTheme.colorScheme.onSurface, fontWeight=FontWeight.SemiBold)
                listOf("in-person" to label("حضوري", "In person", language), "video" to label("مرئي", "Video", language), "phone" to label("هاتف", "Phone", language)).forEach { (value, text) -> Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(visitMode==value,{visitMode=value}); Text(text,color=MaterialTheme.colorScheme.onSurface) } }
                Text(label("حالة الموعد", "Appointment status", language), color=MaterialTheme.colorScheme.onSurface, fontWeight=FontWeight.SemiBold)
                listOf("active" to label("مسجل", "Saved", language), "cancelled" to label("إلغاء الموعد", "Cancel appointment", language)).forEach { (value, text) -> Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(itemStatus==value,{itemStatus=value}); Text(text,color=MaterialTheme.colorScheme.onSurface) } }
                Text(label("تعديل الموعد لا يعني تأكيده من العيادة. تواصل مع الجهة الطبية للتحقق من توفر الوقت.", "Editing does not confirm a clinic booking. Contact the provider to verify availability.", language), color=MaterialTheme.colorScheme.onSurfaceVariant, fontSize=11.sp)
            }
            if(kind=="medications") {
                OutlinedTextField(dose,{dose=it;error=""},modifier=Modifier.fillMaxWidth(),label={Text(label("الجرعة","Dose",language))},singleLine=true,shape=RoundedCornerShape(14.dp))
                Text(label("حالة الدواء", "Medication status", language), color=MaterialTheme.colorScheme.onSurface, fontWeight=FontWeight.SemiBold)
                listOf("active" to label("مستمر", "Current", language), "completed" to label("منتهي", "Completed", language), "discontinued" to label("متوقف", "Discontinued", language)).forEach { (value, title) -> Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(itemStatus==value,{itemStatus=value}); Text(title,color=MaterialTheme.colorScheme.onSurface) } }
            }
        }
        if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,fontSize=12.sp)
        Button(enabled=!busy,onClick={val item=selected!!;busy=true;scope.launch {
            runCatching {
                if(deleting) { repo.delete(token,kind,item.id); if(kind=="reminders" || kind=="medications") ReminderScheduler.cancel(context,item.id); if(kind=="medications") MedicationLocalStore.deletePhoto(context,item.id); null }
                else {
                    val payload=JSONObject().put("title",title.trim())
                    when(kind) {
                        "appointments" -> {
                            if (itemStatus != "cancelled" && !AppointmentDraft(appointmentDate.trim(), appointmentTime.trim(), item.visitType).isValid()) throw IllegalArgumentException(label("تاريخ أو وقت الموعد غير صالح.", "Appointment date or time is invalid.", language))
                            val startsAt = if (itemStatus == "cancelled") item.startsAt else "${appointmentDate.trim()}T${appointmentTime.trim()}:00+03:00"
                            payload.put("starts_at",startsAt).put("visit_type",item.visitType).put("status",itemStatus).put("provider_name",providerName.trim()).put("provider_specialty",providerSpecialty.trim()).put("facility_name",facilityName.trim()).put("location",location.trim()).put("visit_mode",visitMode)
                        }
                        "medications" -> payload.put("medication_name",title.trim()).put("dose",dose.trim()).put("frequency",item.frequency).put("status",itemStatus).put("due_at", item.dueAt)
                        "measurements" -> payload.put("metric",item.metric).put("value",item.value).put("unit",item.unit).put("source",item.source)
                        "reminders" -> payload.put("due_at",item.dueAt).put("notes",item.notes)
                    }
                    val updated=repo.update(token,kind,item.id,payload); if(kind=="reminders") ReminderScheduler.schedule(context,updated.id,updated.title,updated.dueAt); if(kind=="medications" && updated.dueAt.isNotBlank()) ReminderScheduler.scheduleMedicationDaily(context, updated.id, updated.title, updated.dueAt, null, language); updated
                }
            }.onSuccess { updated -> onItemsChanged(if(deleting) items.filterNot { it.id==item.id } else items.map { if(it.id==item.id) updated!! else it }); selected=null; reportOperation(true, if (deleting) label("تم حذف السجل.", "Record deleted.", language) else label("تم حفظ التعديلات.", "Changes saved.", language)) }.onFailure { error=it.message?:"Request failed"; reportOperation(false, error) }
            busy=false
        }},modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(14.dp)) { Text(if(busy) label("جارٍ التنفيذ…","Working…",language) else if(deleting) label("تأكيد الحذف","Confirm delete",language) else label("حفظ التعديلات","Save changes",language)) }
    }
}
