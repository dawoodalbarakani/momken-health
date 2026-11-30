package com.momken.health.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.momken.health.auth.DrugProduct
import com.momken.health.auth.DrugRepository
import kotlinx.coroutines.launch

@Composable
fun DrugCatalogScreen(language:String,token:String) {
 val ar=language=="ar";val repo= remember { DrugRepository() };val scope= rememberCoroutineScope();val context= LocalContext.current
 val scanner= remember { GmsBarcodeScanning.getClient(context, GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128).enableAutoZoom().build()) }
 var query by remember { mutableStateOf("") };var barcode by remember { mutableStateOf("") };var products by remember { mutableStateOf<List<DrugProduct>>(emptyList()) };var selected by remember { mutableStateOf<DrugProduct?>(null) };var alternatives by remember { mutableStateOf<List<DrugProduct>?>(null) };var busy by remember { mutableStateOf(false) };var error by remember { mutableStateOf("") }
 fun runSearch(action:suspend ()->Unit){scope.launch{busy=true;error="";runCatching{action()}.onFailure{error=when((it as? com.momken.health.auth.ApiException)?.status){404->if(ar) "لم يُعثر على هذا الباركود في قاعدة البيانات." else "Barcode not found in catalog.";400->if(ar) "تحقق من قيمة البحث أو الباركود." else "Check the search or barcode value.";else->it.message?:"Request failed"}};busy=false}}
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
  Text(if(ar) "قاعدة الأدوية" else "Medicine catalog",fontSize=23.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onBackground)
  Text(if(ar) "بحث بالاسم التجاري أو العلمي أو المادة الفعالة." else "Search by brand, generic or active ingredient.",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
  OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,label={Text(if(ar) "اسم الدواء أو المادة الفعالة" else "Medicine or active ingredient")},trailingIcon={IconButton(enabled=!busy&&query.trim().length>=2,onClick={runSearch{products=repo.search(token,query.trim());selected=null;alternatives=null}}){Icon(Icons.Default.Search,null)}})
  OutlinedTextField(barcode,{barcode=it.filter(Char::isDigit).take(14)},Modifier.fillMaxWidth(),singleLine=true,label={Text(if(ar) "رقم الباركود (EAN / UPC / GTIN)" else "Barcode number (EAN / UPC / GTIN)")},trailingIcon={Icon(Icons.Default.QrCodeScanner,null)})
  OutlinedButton(onClick={ scanner.startScan().addOnSuccessListener { result -> result.rawValue?.let { raw -> barcode=raw.filter(Char::isDigit).take(14); if(barcode.length in 8..14) runSearch { selected=repo.barcode(token,barcode);products=emptyList();alternatives=null } } }.addOnFailureListener { error=if(ar) "تعذر تشغيل ماسح الباركود. أدخل الرقم يدوياً." else "Barcode scanner unavailable. Enter the number manually." } }, enabled=!busy, modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.CameraAlt,null); Spacer(Modifier.width(8.dp)); Text(if(ar) "مسح الباركود بالكاميرا" else "Scan barcode with camera") }
  Button(onClick={runSearch{selected=repo.barcode(token,barcode);products=emptyList();alternatives=null}},enabled=!busy&&barcode.length in 8..14,modifier=Modifier.fillMaxWidth()) { Text(if(ar) "البحث بالباركود" else "Find by barcode") }
  if(busy) LinearProgressIndicator(Modifier.fillMaxWidth());if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error,fontSize=12.sp)
  selected?.let { product -> DrugProductCard(product,ar);Text(if(ar) "البدائل المطابقة بدقة" else "Strictly equivalent products",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface);Button(onClick={runSearch{alternatives=repo.alternatives(token,product.id)}},enabled=!busy){Text(if(ar) "التحقق من البدائل" else "Check alternatives")};alternatives?.let { list -> if(list.isEmpty()) Text(if(ar) "لا توجد بدائل مكافئة موثقة حالياً. لن نقترح بديلاً غير متحقق." else "No verified equivalent available. Unverified alternatives are not suggested.",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp);list.forEach{DrugProductCard(it,ar)} } }
  LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(products,key={it.id}) { p -> Surface(onClick={selected=p;alternatives=null},color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(14.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){Column(Modifier.fillMaxWidth().padding(12.dp)){Text(if(ar)p.brandAr.ifBlank{p.brandEn}else p.brandEn,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.onSurface);Text(if(ar)p.genericAr.ifBlank{p.genericEn}else p.genericEn,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp);Text("${p.strength} · ${p.form}",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(if(p.trusted&&p.verifiedAt.isNotBlank())if(ar)"مصدر موثوق ومتحقق" else "Verified trusted source" else if(ar)"غير موثق — لا تُعرض بدائل مكافئة" else "Unverified — no equivalent suggestions",fontSize=11.sp,color=if(p.trusted)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)}}} }
 }
}
@Composable private fun DrugProductCard(p:DrugProduct,ar:Boolean){Surface(color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(15.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)){Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){Text(if(ar)p.brandAr.ifBlank{p.brandEn}else p.brandEn,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface);Text(if(ar)p.genericAr.ifBlank{p.genericEn}else p.genericEn,color=MaterialTheme.colorScheme.onSurfaceVariant);Text("${p.strength} · ${p.form} · ${p.route}",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant);if(p.ingredients.isNotEmpty())Text(p.ingredients.joinToString { "${it.name} (${it.amount})" },fontSize=11.sp);Text(if(p.trusted&&p.verifiedAt.isNotBlank())"${if(ar)"مصدر:" else "Source:"} ${p.source}" else if(ar)"المصدر غير معتمد للمكافأة الدوائية" else "Source not approved for equivalence",fontSize=11.sp,color=if(p.trusted)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);if((if(ar)p.warningsAr else p.warningsEn).isNotBlank())Text(if(ar)p.warningsAr else p.warningsEn,color=MaterialTheme.colorScheme.error,fontSize=12.sp)}}}
