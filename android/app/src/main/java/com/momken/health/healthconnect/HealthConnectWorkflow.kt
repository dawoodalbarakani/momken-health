package com.momken.health.healthconnect

import android.content.Intent
import com.momken.health.auth.AndroidCloudSyncConsentStore
import com.momken.health.auth.CloudSyncConsentPolicy
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import kotlinx.coroutines.launch
import java.time.ZoneId

private fun hcLabel(ar: String, en: String, language: String) = if (language == "ar") ar else en

@Composable
fun HealthConnectWorkflow(language: String, token: String) {
    val context = LocalContext.current
    val consentStore = remember { AndroidCloudSyncConsentStore(context) }
    var localConsentGranted by remember { mutableStateOf(CloudSyncConsentPolicy.permits(consentStore.read(), "health_connect")) }
    val scope = rememberCoroutineScope()
    val sdkStatus = remember { HealthConnectClient.getSdkStatus(context, HealthConnectRepository.PROVIDER_PACKAGE) }
    val client = remember(sdkStatus) { if (sdkStatus == HealthConnectClient.SDK_AVAILABLE) runCatching { HealthConnectClient.getOrCreate(context, HealthConnectRepository.PROVIDER_PACKAGE) }.getOrNull() else null }
    val localRepo = remember(client) { client?.let(::HealthConnectRepository) }
    val cloudRepo = remember { HealthConnectSyncRepository() }
    var granted by remember { mutableStateOf<Set<String>>(emptySet()) }
    var snapshot by remember { mutableStateOf<HealthConnectSnapshot?>(null) }
    var cloud by remember { mutableStateOf<HealthConnectCloudStatus?>(null) }
    var cloudRecords by remember { mutableStateOf<List<HealthConnectCloudRecord>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var confirmRevoke by remember { mutableStateOf(false) }
    var backgroundSyncEnabled by remember { mutableStateOf(HealthConnectBackgroundSync.isEnabled(context)) }

    fun refreshLocal() {
        val repo = localRepo ?: return
        scope.launch {
            loading = true
            runCatching { val permissions = repo.grantedPermissions(); granted = permissions; repo.readSnapshot(permissions, zone = ZoneId.systemDefault()) }
                .onSuccess { snapshot = it }
                .onFailure { error = it.message ?: hcLabel("تعذرت قراءة البيانات", "Could not read data", language) }
            loading = false
        }
    }
    fun enableSync() { scope.launch {
        busy = true; error = ""
        consentStore.grant(setOf("health_connect"))
        localConsentGranted = true
        runCatching { cloudRepo.enableConsent(token) }.onSuccess { cloud = it; message = hcLabel("تم تفعيل الموافقة. لن تُرفع البيانات إلا عند اختيار المزامنة.", "Consent enabled. Data is uploaded only when you choose Sync.", language) }
            .onFailure { consentStore.revoke(); localConsentGranted = false; error = it.message ?: "consent_failed" }
        busy = false
    } }
    fun syncNow() { val repo = localRepo ?: return; scope.launch {
        busy = true; error = ""; message = ""
        runCatching {
            check(CloudSyncConsentPolicy.permits(consentStore.read(), "health_connect")) { hcLabel("الموافقة المحلية غير سارية. أعد الموافقة قبل المزامنة.", "Local consent is not active. Renew consent before syncing.", language) }
            val permissions = repo.grantedPermissions(); granted = permissions
            val fresh = repo.readSnapshot(permissions, zone = ZoneId.systemDefault()); snapshot = fresh
            val result = cloudRepo.sync(token, fresh.syncRecords)
            cloud = cloudRepo.status(token)
            cloudRecords = cloudRepo.records(token)
            message = hcLabel("أضيف ${result.inserted}، حُدّث ${result.updated}، الإجمالي ${result.total}", "Added ${result.inserted}, updated ${result.updated}, total ${result.total}", language)
        }.onFailure { error = it.message ?: hcLabel("تعذرت المزامنة", "Sync failed", language) }
        busy = false
    } }
    fun revokeSync() { scope.launch {
        busy = true; error = ""
        consentStore.revoke(); localConsentGranted = false
        HealthConnectBackgroundSync.setEnabled(context, false); backgroundSyncEnabled = false
        runCatching { cloudRepo.revokeConsent(token) }.onSuccess { cloud = it; cloudRecords = emptyList(); message = hcLabel("أُلغيت الموافقة وحُذفت النسخ من خادم Momken.", "Consent revoked and server copies deleted.", language) }
            .onFailure { error = it.message ?: "revoke_failed" }
        busy = false; confirmRevoke = false
    } }

    val permissionLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract(HealthConnectRepository.PROVIDER_PACKAGE)) { granted = it; refreshLocal() }
    LaunchedEffect(localRepo) { if (localRepo != null) refreshLocal() }
    // Do not contact Momken backend on screen entry; cloud status is queried only after explicit consent.

    LazyColumn(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(hcLabel("مصدر البيانات الصحية", "Health data source", language), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Text(hcLabel("قراءة اختيارية للخطوات والنوم من Health Connect.", "Optional read access to steps and sleep from Health Connect.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(hcLabel("الخصوصية أولاً", "Privacy first", language), fontWeight = FontWeight.SemiBold)
                    Text(hcLabel("هناك موافقتان منفصلتان: إذن قراءة Health Connect، وموافقة اختيارية لحفظ نسخة في حساب Momken. لا تتم المزامنة تلقائياً. إلغاء موافقة Momken يحذف النسخ المرفوعة لكنه لا يسحب إذن Android.", "Two separate choices: Health Connect read permission and optional consent to store a copy in Momken. Nothing syncs automatically. Revoking Momken consent deletes uploaded copies but does not revoke Android permission.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
        when (sdkStatus) {
            HealthConnectClient.SDK_UNAVAILABLE -> item { Text(hcLabel("Health Connect غير متاح على هذا الجهاز.", "Health Connect is unavailable on this device.", language), color = MaterialTheme.colorScheme.error) }
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> item { Text(hcLabel("يلزم تحديث Health Connect.", "Health Connect needs an update.", language), color = MaterialTheme.colorScheme.error) }
            else -> {
                item {
                    Button(onClick = { permissionLauncher.launch(HealthConnectRepository.PERMISSIONS) }, modifier = Modifier.fillMaxWidth()) { Text(hcLabel("إدارة أذونات Health Connect", "Manage Health Connect permissions", language)) }
                    if (granted.isNotEmpty()) OutlinedButton(onClick = { refreshLocal() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) { Text(hcLabel("تحديث القراءات المحلية", "Refresh local readings", language)) }
                    if (granted.isNotEmpty()) OutlinedButton(onClick = { runCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) } }, modifier = Modifier.fillMaxWidth()) { Text(hcLabel("إعدادات Health Connect", "Health Connect settings", language)) }
                    if (loading || busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
                if (HealthConnectRepository.READ_STEPS in granted) item { MetricCard(hcLabel("خطوات اليوم", "Today's steps", language), snapshot?.stepsToday?.toString() ?: "—") }
                if (HealthConnectRepository.READ_SLEEP in granted) {
                    item { Text(hcLabel("جلسات النوم خلال آخر 7 أيام", "Sleep sessions in the last 7 days", language), fontWeight = FontWeight.SemiBold) }
                    val sessions = snapshot?.sleepSessions.orEmpty()
                    if (sessions.isEmpty() && !loading) item { Text(hcLabel("لا توجد جلسات نوم متاحة.", "No sleep sessions available.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                    items(sessions) { session -> MetricCard(session.end.atZone(ZoneId.systemDefault()).toLocalDate().toString(), formatHealthDuration(session.durationMinutes, language)) }
                }
                item {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text(hcLabel("مزامنة اختيارية إلى حساب Momken", "Optional sync to your Momken account", language), fontWeight = FontWeight.Bold)
                            Text(hcLabel("لن تُرسل أي قراءة قبل تفعيل الموافقة هنا. يمكنك إلغاء الموافقة وحذف البيانات المرفوعة في أي وقت.", "No readings are sent until you enable consent here. You can revoke consent and delete uploaded data at any time.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                            val enabled = cloud?.enabled == true && localConsentGranted
                            Text(if (enabled) hcLabel("الموافقة مفعّلة · ${cloud?.recordCount ?: 0} سجل على الخادم", "Consent enabled · ${cloud?.recordCount ?: 0} server records", language) else hcLabel("المزامنة السحابية متوقفة", "Cloud sync is off", language), color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            if (!enabled) Button(onClick = { enableSync() }, enabled = !busy && token.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text(hcLabel(if (cloud?.enabled == true) "تجديد الموافقة على هذا الجهاز" else "أوافق على حفظ نسخة في حسابي", if (cloud?.enabled == true) "Renew consent on this device" else "I consent to storing a copy in my account", language)) }
                            else {
                                Button(onClick = { syncNow() }, enabled = !busy && granted.intersect(HealthConnectRepository.PERMISSIONS).isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text(hcLabel("مزامنة الآن", "Sync now", language)) }
                                OutlinedButton(onClick = { confirmRevoke = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(hcLabel("إلغاء الموافقة وحذف النسخ", "Revoke consent and delete copies", language)) }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(hcLabel("المزامنة الدورية في الخلفية", "Scheduled background sync", language), fontWeight = FontWeight.SemiBold)
                                        Text(hcLabel("كل 6 ساعات عند توفر الإنترنت، مع احترام الأذونات والموافقة. يمكنك إيقافها هنا.", "Every 6 hours when online, only while permissions and consent remain active.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Switch(checked = backgroundSyncEnabled, enabled = !busy, onCheckedChange = { enabled ->
                                        backgroundSyncEnabled = enabled
                                        HealthConnectBackgroundSync.setEnabled(context, enabled)
                                    })
                                }
                            }
                            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            if (cloudRecords.isNotEmpty()) {
                                HorizontalDivider()
                                Text(hcLabel("أحدث القراءات المحفوظة على الخادم", "Latest readings stored on server", language), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                cloudRecords.take(5).forEach { record ->
                                    Text("${if (record.metric == "steps") hcLabel("الخطوات", "Steps", language) else hcLabel("مدة النوم", "Sleep duration", language)} · ${record.value.toLong()} ${if (record.metric == "steps") "" else record.unit} · ${record.recordedAt.take(10)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                if (granted.intersect(HealthConnectRepository.PERMISSIONS).isEmpty()) item { Text(hcLabel("لم تمنح أذونات بعد. اختر إدارة الأذونات لتحديد البيانات التي تسمح للتطبيق بقراءتها.", "No permissions granted yet. Manage permissions to choose what the app may read.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) }
                snapshot?.let { current -> item { Text(hcLabel("آخر تحديث محلي: ", "Last local refresh: ", language) + current.refreshedAt.atZone(ZoneId.systemDefault()).toLocalTime().withSecond(0).withNano(0), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp) } }
            }
        }
        if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
    }
    if (confirmRevoke) AlertDialog(
        onDismissRequest = { if (!busy) confirmRevoke = false },
        title = { Text(hcLabel("إلغاء الموافقة؟", "Revoke consent?", language)) },
        text = { Text(hcLabel("سيتم حذف نسخ Health Connect المرفوعة إلى Momken. ستبقى البيانات الأصلية في Health Connect على جهازك.", "Uploaded Health Connect copies will be deleted from Momken. Original data remains in Health Connect on your device.", language)) },
        confirmButton = { TextButton(onClick = { revokeSync() }, enabled = !busy) { Text(hcLabel("إلغاء وحذف", "Revoke and delete", language)) } },
        dismissButton = { TextButton(onClick = { confirmRevoke = false }, enabled = !busy) { Text(hcLabel("إبقاء", "Keep", language)) } }
    )
}

@Composable
private fun MetricCard(title: String, value: String) {
    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), tonalElevation = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
            Text(value, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}
