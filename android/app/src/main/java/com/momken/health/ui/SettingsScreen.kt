package com.momken.health.ui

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

@Composable
fun SettingsScreen(language: String, darkTheme: Boolean, onThemeChange: (Boolean) -> Unit, onLanguageChange: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("momken-health-settings", android.content.Context.MODE_PRIVATE) }
    var notifications by remember { mutableStateOf(preferences.getBoolean("notifications", true)) }
    var healthReminders by remember { mutableStateOf(preferences.getBoolean("health-reminders", true)) }
    var privacyInfo by remember { mutableStateOf(false) }
    val ar = language == "ar"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (ar) "الإعدادات" else "Settings", color = MaterialTheme.colorScheme.onSurface, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(if (ar) "تحكم في تفضيلات تطبيقك وتجربة الرعاية الصحية." else "Manage your app preferences and care experience.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        SettingsGroup(if (ar) "التفضيلات" else "Preferences") {
            SettingsRow(Icons.Default.Language, if (ar) "لغة التطبيق" else "App language", if (ar) "العربية" else "English", onClick = onLanguageChange)
            SettingsToggle(Icons.Default.DarkMode, if (ar) "المظهر الداكن" else "Dark theme", darkTheme, onThemeChange)
            SettingsToggle(Icons.Default.Notifications, if (ar) "الإشعارات" else "Notifications", notifications) { notifications = it; preferences.edit().putBoolean("notifications", it).apply() }
            SettingsToggle(Icons.Default.Alarm, if (ar) "تذكيرات الرعاية" else "Care reminders", healthReminders) { healthReminders = it; preferences.edit().putBoolean("health-reminders", it).apply() }
        }
        SettingsGroup(if (ar) "الخصوصية والأمان" else "Privacy & security") {
            SettingsRow(Icons.Default.Security, if (ar) "الخصوصية والبيانات الصحية" else "Privacy & health data", if (ar) "معرفة كيفية استخدام بياناتك" else "How your data is handled") { privacyInfo = true }
            SettingsRow(Icons.Default.Lock, if (ar) "جلسة آمنة" else "Secure session", if (ar) "رمز الدخول محفوظ بتشفير الجهاز" else "Session token is encrypted on device") {}
        }
        SettingsGroup(if (ar) "حول التطبيق" else "About") {
            SettingsRow(Icons.Default.Favorite, "Momken Health", if (ar) "صحتك، بصورة أوضح" else "Your health, more clearly") {}
            SettingsRow(Icons.Default.Info, if (ar) "الإصدار" else "Version", "0.3.0") {}
        }
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
            Icon(Icons.Default.Logout, null); Spacer(Modifier.width(8.dp)); Text(if (ar) "تسجيل الخروج" else "Sign out")
        }
    }
    if (privacyInfo) HealthModalSheet(if (ar) "خصوصيتك" else "Your privacy", onDismiss = { privacyInfo = false }) {
        Text(if (ar) "تُرسل البيانات الصحية عبر اتصال API موثّق، ويُحدد الخادم سجلاتك وفق حسابك. في بيئة التطوير، يتم الوصول إلى الخادم عبر نفق SSH محلي." else "Health data is sent through an authenticated API. The server scopes records to your account. In development, the backend is reached through a local SSH tunnel.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Button(onClick = { privacyInfo = false }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp)) { Text(if (ar) "حسنًا" else "Got it") }
    }
}

@Composable private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) { Column(Modifier.padding(horizontal = 14.dp), content = content) }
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
