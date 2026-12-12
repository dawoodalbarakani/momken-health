package com.momken.health.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.momken.health.DrugSearchState
import com.momken.health.DrugSearchRequestGate
import com.momken.health.drugSearchState
import com.momken.health.isValidDrugBarcode
import com.momken.health.normalizeDrugBarcode
import com.momken.health.auth.ApiException
import com.momken.health.auth.DrugProduct
import com.momken.health.auth.DrugRepository
import kotlinx.coroutines.launch

@Composable
fun DrugCatalogScreen(language: String, token: String) {
    val ar = language == "ar"
    val repo = remember { DrugRepository() }
    val scope = rememberCoroutineScope()
    val requestGate = remember { DrugSearchRequestGate() }
    val context = LocalContext.current
    val scanner = remember {
        GmsBarcodeScanning.getClient(
            context,
            GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                .enableAutoZoom()
                .build()
        )
    }
    var query by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<DrugProduct>>(emptyList()) }
    var selected by remember { mutableStateOf<DrugProduct?>(null) }
    var alternatives by remember { mutableStateOf<List<DrugProduct>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var hasSearched by remember { mutableStateOf(false) }
    var barcodeSearched by remember { mutableStateOf(false) }

    LaunchedEffect(language) { error = "" }

    fun failureMessage(t: Throwable): String = when ((t as? ApiException)?.status) {
        400 -> if (ar) "رقم الباركود غير صالح. أدخل رقماً من 8 إلى 14 خانة." else "Invalid barcode. Enter 8 to 14 digits."
        401 -> if (ar) "انتهت الجلسة. سجّل الدخول ثم أعد المحاولة." else "Your session expired. Sign in and try again."
        403 -> if (ar) "ليس لديك إذن للوصول إلى معلومات الأدوية." else "You don't have permission to access medicine information."
        404 -> if (ar) "لم يُعثر على دواء بهذا الباركود." else "No medicine was found for this barcode."
        else -> if (ar) "تعذر الاتصال بقاعدة الأدوية. تحقق من الاتصال ثم أعد المحاولة." else "Could not reach the medicine catalog. Check your connection and retry."
    }

    fun searchByName() {
        val term = query.trim()
        if (term.length < 2) return
        val request = requestGate.begin()
        busy = true; error = ""; hasSearched = true; barcodeSearched = false
        selected = null; alternatives = null; products = emptyList()
        scope.launch {
            runCatching { repo.search(token, term) }
                .onSuccess { if (requestGate.isCurrent(request)) products = it }
                .onFailure { if (requestGate.isCurrent(request)) error = failureMessage(it) }
            if (requestGate.isCurrent(request)) busy = false
        }
    }

    fun searchByBarcode(value: String) {
        val code = normalizeDrugBarcode(value)
        barcode = code
        if (!isValidDrugBarcode(code)) return
        val request = requestGate.begin()
        busy = true; error = ""; barcodeSearched = true; hasSearched = true
        selected = null; alternatives = null; products = emptyList()
        scope.launch {
            runCatching { repo.barcode(token, code) }
                .onSuccess { if (requestGate.isCurrent(request)) selected = it }
                .onFailure { if (requestGate.isCurrent(request)) error = failureMessage(it) }
            if (requestGate.isCurrent(request)) busy = false
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (ar) "ابحث بالاسم التجاري أو العلمي أو المادة الفعالة، أو امسح باركود العبوة." else "Search by brand, generic name or active ingredient, or scan the package barcode.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = query, onValueChange = {
                requestGate.invalidate(); busy = false
                query = it
                hasSearched = false; error = ""; products = emptyList(); selected = null; alternatives = null
                barcodeSearched = false
            },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(if (ar) "اسم الدواء أو المادة الفعالة" else "Medicine or active ingredient") },
            trailingIcon = {
                IconButton(onClick = ::searchByName, enabled = !busy && query.trim().length >= 2) {
                    Icon(Icons.Default.Search, contentDescription = if (ar) "بحث" else "Search")
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { searchByName() })
        )
        OutlinedTextField(
            value = barcode,
            onValueChange = {
                requestGate.invalidate(); busy = false
                barcode = normalizeDrugBarcode(it)
                hasSearched = false; error = ""; products = emptyList(); selected = null; alternatives = null
                barcodeSearched = false
            },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(if (ar) "رقم الباركود (8–14 رقماً)" else "Barcode number (8–14 digits)") },
            leadingIcon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { searchByBarcode(barcode) })
        )
        OutlinedButton(
            onClick = {
                scanner.startScan()
                    .addOnSuccessListener { result ->
                        val raw = result.rawValue.orEmpty()
                        val normalized = normalizeDrugBarcode(raw)
                        if (isValidDrugBarcode(normalized)) searchByBarcode(normalized)
                        else error = if (ar) "الباركود المقروء غير صالح. أدخل الرقم يدوياً." else "The scanned code is not a valid GTIN barcode. Enter it manually."
                    }
                    .addOnCanceledListener { }
                    .addOnFailureListener {
                        error = if (ar) "تعذر فتح الكاميرا أو قراءة الباركود. تحقق من خدمات Google Play وأدخل الرقم يدوياً." else "Could not open the camera or read the barcode. Check Google Play services or enter it manually."
                    }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (ar) "مسح باركود العبوة بالكاميرا" else "Scan package barcode")
        }
        Button(
            onClick = { searchByBarcode(barcode) },
            enabled = !busy && isValidDrugBarcode(barcode),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (ar) "البحث بالباركود" else "Search barcode") }

        when (drugSearchState(busy, error.isNotBlank(), if (barcodeSearched) if (selected == null) 0 else 1 else products.size, hasSearched)) {
            DrugSearchState.LOADING -> LinearProgressIndicator(Modifier.fillMaxWidth())
            DrugSearchState.ERROR -> Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            DrugSearchState.EMPTY -> Text(
                if (ar) "لا توجد نتائج مطابقة. تحقق من الاسم أو رقم الباركود وحاول مجدداً." else "No matching medicines found. Check the name or barcode and try again.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
            )
            DrugSearchState.IDLE -> Text(
                if (ar) "ابدأ بكتابة اسم الدواء أو امسح الباركود للبحث." else "Enter a medicine name or scan a barcode to begin.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
            )
            DrugSearchState.RESULTS -> Unit
        }

        selected?.let { product ->
            DrugProductCard(product, ar)
            Text(if (ar) "البدائل المطابقة بدقة" else "Verified equivalent alternatives", fontWeight = FontWeight.Bold)
            Button(onClick = {
                val request = requestGate.begin()
                busy = true; error = ""; alternatives = null
                scope.launch {
                    runCatching { repo.alternatives(token, product.id) }
                        .onSuccess { if (requestGate.isCurrent(request)) alternatives = it }
                        .onFailure { if (requestGate.isCurrent(request)) error = failureMessage(it) }
                    if (requestGate.isCurrent(request)) busy = false
                }
            }, enabled = !busy) { Text(if (ar) "التحقق من البدائل" else "Check alternatives") }
            alternatives?.let { list ->
                if (list.isEmpty()) Text(
                    if (ar) "لا توجد بدائل مكافئة موثقة حالياً. لن نقترح بديلاً غير متحقق." else "No verified equivalent is currently available. Unverified alternatives are not suggested.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                )
                list.forEach { DrugProductCard(it, ar) }
            }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(products, key = { it.id }) { product ->
                Surface(
                    onClick = { selected = product; alternatives = null },
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (ar) product.brandAr.ifBlank { product.brandEn } else product.brandEn, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Text(if (ar) product.genericAr.ifBlank { product.genericEn } else product.genericEn, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        Text("${product.strength} · ${product.form}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            if (product.trusted && product.verifiedAt.isNotBlank()) if (ar) "مصدر موثوق ومتحقق" else "Verified trusted source"
                            else if (ar) "غير موثق — لا تُعرض بدائل مكافئة" else "Unverified — no equivalent suggestions",
                            fontSize = 11.sp, color = if (product.trusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrugProductCard(product: DrugProduct, ar: Boolean) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(15.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(if (ar) product.brandAr.ifBlank { product.brandEn } else product.brandEn, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(if (ar) product.genericAr.ifBlank { product.genericEn } else product.genericEn, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${product.strength} · ${product.form} · ${product.route}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (product.ingredients.isNotEmpty()) Text(product.ingredients.joinToString { "${it.name} (${it.amount})" }, fontSize = 11.sp)
            Text(
                if (product.trusted && product.verifiedAt.isNotBlank()) "${if (ar) "المصدر:" else "Source:"} ${product.source}"
                else if (ar) "المصدر غير معتمد للمكافأة الدوائية" else "Source not approved for equivalence",
                fontSize = 11.sp, color = if (product.trusted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            if ((if (ar) product.warningsAr else product.warningsEn).isNotBlank()) Text(if (ar) product.warningsAr else product.warningsEn, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            if ((if (ar) product.instructionsAr else product.instructionsEn).isNotBlank()) Text(if (ar) product.instructionsAr else product.instructionsEn, style = MaterialTheme.typography.bodySmall)
        }
    }
}
