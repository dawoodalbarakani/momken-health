package com.momken.health.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.momken.health.auth.DrugAdminRepository
import com.momken.health.auth.DrugImportAdmin
import com.momken.health.auth.DrugImportFileParser
import com.momken.health.auth.DrugSourceAdmin
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.io.ByteArrayOutputStream

@Composable
fun DrugAdminScreen(language: String, token: String, onBack: () -> Unit) {
    val ar = language == "ar"
    val repo = remember { DrugAdminRepository() }
    val scope = rememberCoroutineScope()
    var sources by remember { mutableStateOf<List<DrugSourceAdmin>>(emptyList()) }
    var batches by remember { mutableStateOf<List<DrugImportAdmin>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var rejecting by remember { mutableStateOf<DrugImportAdmin?>(null) }
    var approvingSource by remember { mutableStateOf<DrugSourceAdmin?>(null) }
    var evidenceUrl by remember { mutableStateOf("") }
    var verificationNotes by remember { mutableStateOf("") }
    var reviewing by remember { mutableStateOf<DrugImportAdmin?>(null) }
    var reviewProducts by remember { mutableStateOf<JSONArray?>(null) }
    var reviewAcknowledged by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var selectedSourceId by remember { mutableStateOf("") }
    var sourceMenu by remember { mutableStateOf(false) }
    var countryCode by remember { mutableStateOf("YE") }
    var sourceVersion by remember { mutableStateOf("") }
    var previewJson by remember { mutableStateOf("") }
    var previewCount by remember { mutableIntStateOf(0) }
    var selectedFile by remember { mutableStateOf("") }
    val context = LocalContext.current

    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runCatching {
            val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
                ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= 5 * 1024 * 1024) { "File exceeds 5 MB" }
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            } ?: throw IllegalArgumentException("Unable to read selected file")
            val mime = context.contentResolver.getType(uri).orEmpty()
            val parseName = when {
                name.endsWith(".json", true) || mime.contains("json", true) -> "catalog.json"
                name.endsWith(".csv", true) || mime.contains("csv", true) -> "catalog.csv"
                else -> throw IllegalArgumentException("Choose a .csv or .json file")
            }
            val products = DrugImportFileParser.parse(parseName, bytes.toString(Charsets.UTF_8))
            previewJson = products.toString()
            previewCount = products.length()
            selectedFile = name
            if (sourceVersion.isBlank()) sourceVersion = "manual-import"
            info = if (ar) "تمت قراءة الملف. راجع العدد والبيانات قبل الإيداع." else "File parsed. Review the preview before staging."
            error = ""
        }.onFailure {
            previewJson = ""
            previewCount = 0
            error = it.message ?: "Invalid import file"
        }
    }

    fun refresh() {
        scope.launch {
            busy = true
            error = ""
            runCatching {
                sources = repo.sources(token)
                batches = repo.imports(token)
                if (selectedSourceId.isBlank()) selectedSourceId = sources.firstOrNull()?.id.orEmpty()
            }.onFailure {
                error = if ((it as? com.momken.health.auth.ApiException)?.status == 403) {
                    if (ar) "هذه الصفحة لمسؤول المنصة فقط." else "Platform administrator access required."
                } else it.message ?: "Request failed"
            }
            busy = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (ar) "إدارة قاعدة الأدوية" else "Drug data administration", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onBack) { Text(if (ar) "رجوع" else "Back") }
        }
        Text(if (ar) "مصادر البيانات واعتماد دفعات الاستيراد" else "Data sources and import approvals", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::refresh, enabled = !busy) { Text(if (ar) "تحديث" else "Refresh") }
            if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        if (info.isNotBlank()) Text(info, color = MaterialTheme.colorScheme.primary)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (ar) "استيراد ملف أدوية (CSV / JSON)" else "Import medicine file (CSV / JSON)", style = MaterialTheme.typography.titleMedium)
                Box {
                    OutlinedButton(onClick = { sourceMenu = true }, enabled = sources.isNotEmpty()) {
                        Text(sources.firstOrNull { it.id == selectedSourceId }?.name ?: if (ar) "اختر المصدر" else "Choose source")
                    }
                    DropdownMenu(expanded = sourceMenu, onDismissRequest = { sourceMenu = false }) {
                        sources.forEach { source ->
                            DropdownMenuItem(
                                text = { Text("${source.name} · ${source.country}") },
                                onClick = { selectedSourceId = source.id; countryCode = source.country; sourceMenu = false }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(countryCode, { countryCode = it.take(2).uppercase() }, label = { Text(if (ar) "الدولة" else "Country") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(sourceVersion, { sourceVersion = it.take(100) }, label = { Text(if (ar) "إصدار المصدر" else "Source version") }, modifier = Modifier.weight(2f), singleLine = true)
                }
                OutlinedButton(onClick = { importPicker.launch(arrayOf("text/csv", "application/json", "text/plain")) }, enabled = !busy) {
                    Text(if (ar) "اختيار ملف" else "Choose file")
                }
                if (selectedFile.isNotBlank()) Text("$selectedFile · $previewCount ${if (ar) "سجل" else "products"}", style = MaterialTheme.typography.bodySmall)
                if (previewJson.isNotBlank()) {
                    Text(if (ar) "معاينة: أول سجلين" else "Preview: first two records", style = MaterialTheme.typography.labelLarge)
                    Text(
                        runCatching {
                            JSONArray(previewJson).let { a ->
                                (0 until minOf(2, a.length())).joinToString("\n") {
                                    a.getJSONObject(it).optString("brand_name") + " — " + a.getJSONObject(it).optString("generic_name")
                                }
                            }
                        }.getOrDefault(""),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        enabled = !busy && selectedSourceId.isNotBlank() && countryCode.length == 2 && sourceVersion.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                error = ""
                                runCatching {
                                    repo.stageImport(token, selectedSourceId, countryCode, sourceVersion, JSONArray(previewJson))
                                    info = if (ar) "أودعت الدفعة للمراجعة فقط؛ لم تتم إضافة الأدوية إلى البحث." else "Batch staged for review only; medicines are not searchable yet."
                                    previewJson = ""
                                    previewCount = 0
                                    selectedFile = ""
                                    refresh()
                                }.onFailure { error = it.message ?: "Import staging failed" }
                                busy = false
                            }
                        }
                    ) { Text(if (ar) "إيداع للمراجعة فقط" else "Stage for review only") }
                }
                Text(
                    if (ar) "لن تُضاف الأدوية إلى البحث قبل اعتماد مسؤول المنصة. الحد الأقصى 5 MB."
                    else "Nothing enters the searchable catalog until a platform administrator approves it. Maximum 5 MB.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(if (ar) "المصادر" else "Sources", style = MaterialTheme.typography.titleMedium) }
            items(sources, key = { it.id }) { source ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(source.name, style = MaterialTheme.typography.titleSmall)
                        Text("${source.country} · ${source.trust} · ${if (source.active) if (ar) "نشط" else "Active" else if (ar) "غير معتمد" else "Inactive"}")
                        Text(source.url, style = MaterialTheme.typography.bodySmall)
                        Text(if (ar) "الإصدار: ${source.version.ifBlank { "غير محدد" }}" else "Version: ${source.version.ifBlank { "Not set" }}", style = MaterialTheme.typography.bodySmall)
                        if (source.notes.isNotBlank()) Text(source.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (source.evidenceUrl.isNotBlank()) Text(if (ar) "دليل التحقق: ${source.evidenceUrl}" else "Verification evidence: ${source.evidenceUrl}", style = MaterialTheme.typography.bodySmall)
                        if (!source.active) OutlinedButton(enabled = !busy, onClick = {
                            approvingSource = source
                            evidenceUrl = source.evidenceUrl
                            verificationNotes = source.verificationNotes
                        }) { Text(if (ar) "مراجعة دليل المصدر" else "Review source evidence") }
                    }
                }
            }
            item { Text(if (ar) "دفعات الاستيراد" else "Import batches", style = MaterialTheme.typography.titleMedium) }
            items(batches, key = { it.id }) { batch ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(batch.source, style = MaterialTheme.typography.titleSmall)
                        Text("${batch.country} · ${batch.version} · ${batch.products} ${if (ar) "دواء" else "products"}")
                        Text("${batch.status} · SHA-256 ${batch.checksum.take(16)}…", style = MaterialTheme.typography.bodySmall)
                        if (batch.reason.isNotBlank()) Text(batch.reason, color = MaterialTheme.colorScheme.error)
                        if (batch.status == "pending_review") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching {
                                        val detail = repo.importDetail(token, batch.id)
                                        reviewProducts = detail.optJSONArray("products") ?: JSONArray()
                                        reviewing = batch
                                        reviewAcknowledged = false
                                    }.onFailure { error = it.message ?: "Unable to load batch details" }
                                    busy = false
                                }
                            }) { Text(if (ar) "فتح المراجعة" else "Open review") }
                            OutlinedButton(enabled = !busy, onClick = { rejecting = batch }) { Text(if (ar) "رفض" else "Reject") }
                        }
                    }
                }
            }
        }
    }

    reviewing?.let { batch ->
        val products = reviewProducts ?: JSONArray()
        AlertDialog(
            onDismissRequest = { reviewing = null; reviewProducts = null; reviewAcknowledged = false },
            title = { Text(if (ar) "مراجعة محتوى دفعة الأدوية" else "Review medicine import") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${batch.source} · ${batch.country} · ${batch.version}", style = MaterialTheme.typography.bodySmall)
                    Text("${products.length()} ${if (ar) "سجل دوائي" else "medicine records"}")
                    Text(if (ar) "راجع الأسماء والتركيز والشكل الصيدلاني والطريق والمكونات والمراجع قبل الاعتماد:" else "Inspect names, strength, dosage form, route, ingredients and source references before approval:", style = MaterialTheme.typography.bodySmall)
                    LazyColumn(Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items((0 until products.length()).toList()) { index ->
                            val product = products.optJSONObject(index) ?: org.json.JSONObject()
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("${index + 1}. ${product.optString("brand_name")} · ${product.optString("generic_name")}", style = MaterialTheme.typography.titleSmall)
                                    Text("${product.optString("strength")} · ${product.optString("dosage_form")} · ${product.optString("route")}", style = MaterialTheme.typography.bodySmall)
                                    val ingredients = product.optJSONArray("ingredients") ?: JSONArray()
                                    Text("${if (ar) "المكونات الفعالة" else "Active ingredients"}: ${ingredients.length()}", style = MaterialTheme.typography.bodySmall)
                                    Text(product.optString("source_reference"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Checkbox(checked = reviewAcknowledged, onCheckedChange = { reviewAcknowledged = it })
                        Text(if (ar) "راجعت سجلات الدفعة ومصادرها وأتحمل مسؤولية اعتمادها." else "I reviewed the batch records and source references and accept responsibility for approval.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = reviewAcknowledged && !busy && products.length() > 0, onClick = {
                    scope.launch {
                        busy = true
                        runCatching {
                            repo.approveImport(token, batch.id)
                            info = if (ar) "تم استيراد الدفعة بعد المراجعة." else "Batch imported after review."
                            reviewing = null
                            reviewProducts = null
                            reviewAcknowledged = false
                            refresh()
                        }.onFailure { error = it.message ?: "Import failed" }
                        busy = false
                    }
                }) { Text(if (ar) "اعتماد وإدراج" else "Approve and import") }
            },
            dismissButton = { TextButton(onClick = { reviewing = null; reviewProducts = null; reviewAcknowledged = false }) { Text(if (ar) "إغلاق" else "Close") } }
        )
    }

    approvingSource?.let { source ->
        AlertDialog(
            onDismissRequest = { approvingSource = null },
            title = { Text(if (ar) "التحقق من المصدر الرسمي" else "Verify official source") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(source.name)
                    Text(if (ar) "لا تفعّل المصدر إلا بعد التحقق يدوياً من ملكية النطاق، وصفة الجهة، ومصدر البيانات وشروط استخدامها." else "Activate only after manually verifying domain ownership, regulator authority, data provenance and usage terms.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(evidenceUrl, { evidenceUrl = it }, label = { Text(if (ar) "رابط دليل رسمي HTTPS" else "Official evidence HTTPS URL") }, singleLine = true)
                    OutlinedTextField(verificationNotes, { verificationNotes = it.take(2000) }, label = { Text(if (ar) "ملاحظات التحقق (30 حرفاً على الأقل)" else "Verification notes (at least 30 chars)") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && evidenceUrl.trim().startsWith("https://") && verificationNotes.trim().length >= 30, onClick = {
                    scope.launch {
                        busy = true
                        runCatching {
                            repo.approveSource(token, source.id, evidenceUrl.trim(), verificationNotes.trim())
                            approvingSource = null
                            info = if (ar) "تم تفعيل المصدر مع حفظ دليل التحقق." else "Source activated with verification evidence recorded."
                            refresh()
                        }.onFailure { error = it.message ?: "Source verification failed" }
                        busy = false
                    }
                }) { Text(if (ar) "تأكيد التحقق والتفعيل" else "Verify and activate") }
            },
            dismissButton = { TextButton(onClick = { approvingSource = null }) { Text(if (ar) "إلغاء" else "Cancel") } }
        )
    }

    rejecting?.let { batch ->
        AlertDialog(
            onDismissRequest = { rejecting = null },
            title = { Text(if (ar) "رفض دفعة الاستيراد" else "Reject import batch") },
            text = { OutlinedTextField(reason, { reason = it }, label = { Text(if (ar) "سبب الرفض" else "Reason") }) },
            confirmButton = {
                TextButton(enabled = reason.isNotBlank(), onClick = {
                    scope.launch {
                        runCatching {
                            repo.rejectImport(token, batch.id, reason)
                            rejecting = null
                            reason = ""
                            refresh()
                        }.onFailure { error = it.message ?: "Failed" }
                    }
                }) { Text(if (ar) "تأكيد الرفض" else "Confirm rejection") }
            },
            dismissButton = { TextButton(onClick = { rejecting = null }) { Text(if (ar) "إلغاء" else "Cancel") } }
        )
    }
}
