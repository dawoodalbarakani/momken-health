package com.momken.health.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.momken.health.auth.LocalAttachmentVaultRegistry
import com.momken.health.auth.LocalHealthBackupManager
import com.momken.health.auth.LocalHealthVaultRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun SettingsScreen(language: String, darkTheme: Boolean, accountLinked: Boolean, onThemeChange: (Boolean) -> Unit, onLanguageChange: () -> Unit, onPermissions: () -> Unit, onLinkAccount: () -> Unit, onSignOut: () -> Unit, onLocalDataRestored: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember { context.getSharedPreferences("momken-health-settings", android.content.Context.MODE_PRIVATE) }
    var notifications by remember { mutableStateOf(preferences.getBoolean("notifications", true)) }
    var healthReminders by remember { mutableStateOf(preferences.getBoolean("health-reminders", true)) }
    var privacyInfo by remember { mutableStateOf(false) }
    var backupDialog by remember { mutableStateOf<String?>(null) }
    var backupPassphrase by remember { mutableStateOf("") }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var selectedBackupUri by remember { mutableStateOf<Uri?>(null) }
    var backupFeedback by remember { mutableStateOf<String?>(null) }
    var backupBusy by remember { mutableStateOf(false) }
    val ar = language == "ar"

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        if (uri != null && passphrase != null) {
            backupBusy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val vault = LocalHealthVaultRegistry.current ?: error("Local health vault is unavailable")
                        val attachments = LocalAttachmentVaultRegistry.current ?: error("Local attachment vault is unavailable")
                        val (envelope, summary) = LocalHealthBackupManager(vault, attachments).createEncryptedBackup(passphrase)
                        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
                            output.write(envelope.toByteArray(StandardCharsets.UTF_8))
                            output.flush()
                        } ?: error("Unable to write the selected backup file")
                        summary
                    }
                }
                backupPassphrase = ""
                backupBusy = false
                backupFeedback = result.fold(
                    { summary -> if (ar) "تم إنشاء النسخة المشفرة. السجلات: ${summary.medicalRecordCount}، المرفقات: ${summary.attachmentCount}." else "Encrypted backup created. Records: ${summary.medicalRecordCount}, attachments: ${summary.attachmentCount}." },
                    { error -> if (ar) "تعذر إنشاء النسخة الاحتياطية: ${error.localizedMessage ?: "خطأ غير معروف"}" else "Backup could not be created: ${error.localizedMessage ?: "Unknown error"}" }
                )
            }
        } else {
            backupPassphrase = ""
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedBackupUri = uri
            backupPassphrase = ""
            backupDialog = "restore"
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (ar) "تحكم في تفضيلات تطبيقك وتجربة الرعاية الصحية." else "Manage your app preferences and care experience.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        SettingsGroup(if (ar) "التفضيلات" else "Preferences") {
            SettingsRow(Icons.Default.Language, if (ar) "لغة التطبيق" else "App language", if (ar) "العربية" else "English", onClick = onLanguageChange)
            SettingsToggle(Icons.Default.DarkMode, if (ar) "المظهر الداكن" else "Dark theme", darkTheme, onThemeChange)
            SettingsToggle(Icons.Default.Notifications, if (ar) "الإشعارات" else "Notifications", notifications) { notifications = it; preferences.edit().putBoolean("notifications", it).apply() }
            SettingsToggle(Icons.Default.Alarm, if (ar) "تذكيرات الرعاية" else "Care reminders", healthReminders) { healthReminders = it; preferences.edit().putBoolean("health-reminders", it).apply() }
        }
        SettingsGroup(if (ar) "الخصوصية والأمان" else "Privacy & security") {
            SettingsRow(Icons.Default.Security, if (ar) "مركز الصلاحيات" else "Permission center", if (ar) "عرض الأذونات الممنوحة وغير الممنوحة" else "View granted and missing permissions", onPermissions)
            SettingsRow(Icons.Default.Security, if (ar) "الخصوصية والبيانات الصحية" else "Privacy & health data", if (ar) "معرفة كيفية استخدام بياناتك" else "How your data is handled") { privacyInfo = true }
            SettingsRow(Icons.Default.Lock, if (ar) "الملف الصحي المحلي" else "Local health vault", if (ar) "بياناتك محفوظة محليًا بتشفير الجهاز ولا تُرفع تلقائيًا" else "Your health data is encrypted on this device and is never uploaded automatically")
            SettingsRow(Icons.Default.Cloud, if (ar) "المزامنة السحابية" else "Cloud sync", if (ar) "غير متاحة بعد؛ تبقى بياناتك على هذا الجهاز" else "Not available yet; your data stays on this device") {}
        }
        SettingsGroup(if (ar) "النسخ الاحتياطي والاستعادة" else "Backup & restore") {
            SettingsRow(Icons.Default.EnhancedEncryption, if (ar) "تصدير نسخة مشفرة" else "Export encrypted backup", if (ar) "حفظ الملف الصحي والمرفقات بعبارة مرور تختارها" else "Save your health record and attachments with your own passphrase") { backupDialog = "export"; backupPassphrase = "" }
            SettingsRow(Icons.Default.Restore, if (ar) "استعادة نسخة مشفرة" else "Restore encrypted backup", if (ar) "استعادة بياناتك من ملف نسخة احتياطية" else "Restore your data from an encrypted backup file") { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream")) }
            if (backupBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        SettingsGroup(if (ar) "حول التطبيق" else "About") {
            SettingsRow(Icons.Default.Favorite, "Momken Health", if (ar) "صحتك، بصورة أوضح" else "Your health, more clearly") {}
            SettingsRow(Icons.Default.Info, if (ar) "الإصدار" else "Version", "0.3.0") {}
        }
        if (accountLinked) {
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Icon(Icons.Default.Logout, null); Spacer(Modifier.width(8.dp)); Text(if (ar) "فصل الحساب مع الاحتفاظ بالبيانات المحلية" else "Disconnect account; keep local data")
            }
        } else {
            OutlinedButton(onClick = onLinkAccount, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.Cloud, null); Spacer(Modifier.width(8.dp)); Text(if (ar) "ربط حساب اختياري" else "Link an optional account")
            }
        }
    }

    if (backupDialog != null) {
        val isExport = backupDialog == "export"
        AlertDialog(
            onDismissRequest = { if (!backupBusy) { backupDialog = null; backupPassphrase = ""; selectedBackupUri = null } },
            title = { Text(if (isExport) { if (ar) "تصدير نسخة مشفرة" else "Export encrypted backup" } else { if (ar) "استعادة النسخة الاحتياطية" else "Restore backup" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isExport) {
                        if (ar) "اختر عبارة مرور قوية من 12 حرفًا على الأقل. لن تُحفظ العبارة داخل التطبيق. احتفظ بها؛ لا يمكن استعادة النسخة بدونها." else "Choose a strong passphrase of at least 12 characters. The app will not save it. Keep it safe; the backup cannot be restored without it."
                    } else {
                        if (ar) "سيتم التحقق من الملف أولًا. عند التأكيد، سيحل محتواه محل البيانات الصحية المحلية الحالية. أدخل عبارة المرور المستخدمة عند التصدير." else "The file will be validated first. On confirmation, its contents will replace the current local health data. Enter the passphrase used during export."
                    }, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (ar) "عبارة مرور النسخة" else "Backup passphrase") },
                        singleLine = true
                    )
                    if (!isExport) Text(if (ar) "تحذير: الاستعادة تستبدل الملف الصحي والمرفقات الحالية على هذا الجهاز." else "Warning: restore replaces the current health record and attachments on this device.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(enabled = !backupBusy && backupPassphrase.length >= 12, onClick = {
                    val passphrase = backupPassphrase
                    backupPassphrase = ""
                    backupDialog = null
                    if (isExport) {
                        pendingExportPassphrase = passphrase
                        exportLauncher.launch("momken-health-backup.json")
                    } else {
                        val uri = selectedBackupUri
                        selectedBackupUri = null
                        if (uri != null) {
                            backupBusy = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                                            val output = java.io.ByteArrayOutputStream()
                                            val buffer = ByteArray(8192)
                                            var total = 0
                                            while (true) {
                                                val count = input.read(buffer)
                                                if (count < 0) break
                                                total += count
                                                require(total <= 160 * 1024 * 1024) { "Backup file exceeds the 160 MB limit" }
                                                output.write(buffer, 0, count)
                                            }
                                            String(output.toByteArray(), StandardCharsets.UTF_8)
                                        } ?: error("Unable to read the selected backup file")
                                        val vault = LocalHealthVaultRegistry.current ?: error("Local health vault is unavailable")
                                        val attachments = LocalAttachmentVaultRegistry.current ?: error("Local attachment vault is unavailable")
                                        LocalHealthBackupManager(vault, attachments).restoreEncryptedBackup(raw, passphrase)
                                    }
                                }
                                backupBusy = false
                                backupFeedback = result.fold(
                                    { summary -> onLocalDataRestored(); if (ar) "تمت الاستعادة بنجاح. السجلات: ${summary.medicalRecordCount}، المرفقات: ${summary.attachmentCount}." else "Restore completed. Records: ${summary.medicalRecordCount}, attachments: ${summary.attachmentCount}." },
                                    { error -> if (ar) "تعذرت الاستعادة. احتفظ بملف النسخة الاحتياطية ولا تحذفه، ثم أعد المحاولة بعد مراجعة التخزين المحلي: ${error.localizedMessage ?: "خطأ غير معروف"}" else "Restore failed. Keep the backup file and do not delete it; review local storage before retrying: ${error.localizedMessage ?: "Unknown error"}" }
                                )
                            }
                        }
                    }
                }) { Text(if (isExport) { if (ar) "متابعة" else "Continue" } else { if (ar) "تأكيد الاستعادة" else "Confirm restore" }) }
            },
            dismissButton = { TextButton(enabled = !backupBusy, onClick = { backupDialog = null; backupPassphrase = ""; selectedBackupUri = null }) { Text(if (ar) "إلغاء" else "Cancel") } }
        )
    }

    if (backupFeedback != null) {
        AlertDialog(onDismissRequest = { backupFeedback = null }, title = { Text(if (ar) "النسخ الاحتياطي" else "Backup") },
            text = { Text(backupFeedback.orEmpty()) },
            confirmButton = { TextButton(onClick = { backupFeedback = null }) { Text(if (ar) "حسنًا" else "OK") } })
    }

    if (privacyInfo) HealthModalSheet(if (ar) "خصوصيتك" else "Your privacy", onDismiss = { privacyInfo = false }) {
        Text(if (ar) "يُنشأ ملفك الصحي ويُحفظ على هذا الجهاز داخل مساحة التطبيق المشفرة. لا تحتاج إلى حساب أو اتصال بالإنترنت لإضافة معلوماتك الصحية أو عرضها. ربط الحساب لا يعني الموافقة على رفع السجل الصحي؛ لا تتم أي مزامنة إلا بعد موافقة مستقلة وواضحة تحدد البيانات والغرض والجهة المستلمة." else "Your health profile is created and stored in this device's encrypted app storage. No account or internet connection is needed to add or view health information. Linking an account does not consent to uploading your health record; syncing requires separate, explicit consent describing the data, purpose and recipient.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Button(onClick = { privacyInfo = false }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (ar) "حسنًا" else "Got it") }
    }
}

@Composable private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(23.dp), tonalElevation = 0.dp, shadowElevation = 1.dp) { Column(Modifier.padding(horizontal = 14.dp), content = content) }
    }
}
@Composable private fun SettingsRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) { Text(title, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp) }
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun SettingsToggle(icon: ImageVector, title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)); Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Switch(checked, onCheckedChange)
    }
}
