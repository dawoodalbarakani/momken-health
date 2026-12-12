package com.momken.health.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.momken.health.healthconnect.HealthConnectRepository
import kotlinx.coroutines.launch

private data class PermissionRow(val key:String,val titleAr:String,val titleEn:String,val detailAr:String,val detailEn:String,val permission:String?)
private fun permissionRows() = listOf(
    PermissionRow("notifications","الإشعارات","Notifications","لتذكيرات الأدوية والمواعيد والتنبيهات الصحية.","For medication, appointment and health reminders.",if(Build.VERSION.SDK_INT>=33) Manifest.permission.POST_NOTIFICATIONS else null),
    PermissionRow("health","Health Connect","Health Connect","لقراءة الخطوات والنوم بعد موافقتك.","To read steps and sleep after your consent.",null)
)
private fun notificationGranted(context:Context,row:PermissionRow):Boolean {
    val runtimePermissionGranted = row.permission == null ||
        ContextCompat.checkSelfPermission(context,row.permission)==PackageManager.PERMISSION_GRANTED
    val appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    return notificationPermissionGranted(Build.VERSION.SDK_INT,runtimePermissionGranted,appNotificationsEnabled)
}

@Composable
fun PermissionCenterScreen(language:String) {
    val context= LocalContext.current
    val lifecycleOwner= LocalLifecycleOwner.current
    val scope= rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var grantedHealthPermissions by remember { mutableStateOf<Set<String>>(emptySet()) }
    var healthStatus by remember { mutableStateOf(HealthConnectPermissionStatus.UNAVAILABLE) }
    val sdkStatus = remember { HealthConnectClient.getSdkStatus(context, HealthConnectRepository.PROVIDER_PACKAGE) }
    val healthClient = remember(sdkStatus) { if(sdkStatus==HealthConnectClient.SDK_AVAILABLE) runCatching { HealthConnectClient.getOrCreate(context,HealthConnectRepository.PROVIDER_PACKAGE) }.getOrNull() else null }
    val rows=remember { permissionRows() }
    DisposableEffect(lifecycleOwner) {
        val observer=LifecycleEventObserver { _, event -> if(event==Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationLauncher= rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    val healthLauncher= rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract(HealthConnectRepository.PROVIDER_PACKAGE)) { grantedHealthPermissions=it; refresh++ }

    LaunchedEffect(refresh, healthClient) {
        val client=healthClient
        if(client==null) healthStatus=HealthConnectPermissionStatus.UNAVAILABLE
        else scope.launch {
            runCatching { client.permissionController.getGrantedPermissions() }
                .onSuccess { grantedHealthPermissions=it; healthStatus=healthConnectPermissionStatus(true,it,HealthConnectRepository.PERMISSIONS) }
                .onFailure { healthStatus=HealthConnectPermissionStatus.UNAVAILABLE }
        }
    }

    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(if(language=="ar") "راجع أذونات جهازك وتحكم بها في أي وقت." else "Review your device permissions and manage them at any time.",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
        rows.forEach { row ->
            val notificationOk=if(row.key=="notifications") notificationGranted(context,row) else false
            val hcStatus=healthStatus
            val granted=if(row.key=="notifications") notificationOk else hcStatus==HealthConnectPermissionStatus.GRANTED
            val statusText=if(row.key=="notifications") {
                if(granted) if(language=="ar") "تم المنح" else "Granted" else if(language=="ar") "غير ممنوح" else "Not granted"
            } else when(hcStatus) {
                HealthConnectPermissionStatus.GRANTED -> if(language=="ar") "تم منح الإذنين" else "Both permissions granted"
                HealthConnectPermissionStatus.PARTIAL -> if(language=="ar") "ممنوح جزئيًا (${grantedHealthPermissions.intersect(HealthConnectRepository.PERMISSIONS).size}/2)" else "Partially granted (${grantedHealthPermissions.intersect(HealthConnectRepository.PERMISSIONS).size}/2)"
                HealthConnectPermissionStatus.NOT_GRANTED -> if(language=="ar") "غير ممنوح" else "Not granted"
                HealthConnectPermissionStatus.UNAVAILABLE -> if(language=="ar") "غير متاح على هذا الجهاز" else "Unavailable on this device"
            }
            Surface(Modifier.fillMaxWidth().clickable {
                when(row.key) {
                    "notifications" -> if(row.permission!=null && !notificationOk) notificationLauncher.launch(row.permission) else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))
                    "health" -> if(healthClient!=null) healthLauncher.launch(HealthConnectRepository.PERMISSIONS) else runCatching { context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)) }
                }
            },color=MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(20.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)) {
                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Icon(if(row.key=="notifications") Icons.Default.Notifications else Icons.Default.Favorite,null,tint=MaterialTheme.colorScheme.primary,modifier=Modifier.size(25.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(if(language=="ar") row.titleAr else row.titleEn,color=MaterialTheme.colorScheme.onSurface,fontWeight=androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(if(language=="ar") row.detailAr else row.detailEn,color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=11.sp)
                        Text(statusText,color=if(granted || (row.key=="health" && hcStatus==HealthConnectPermissionStatus.PARTIAL)) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,fontSize=11.sp)
                    }
                    Icon(Icons.Default.ChevronRight,null,tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text(if(language=="ar") "لا نطلب الوصول إلى الصور أو الكاميرا بشكل دائم؛ اختيار الصور والماسح يستخدمان واجهات النظام عند الحاجة." else "Photo selection and barcode scanning use Android system interfaces only when needed; no permanent photo or camera access is requested.",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp,lineHeight=18.sp)
    }
}
