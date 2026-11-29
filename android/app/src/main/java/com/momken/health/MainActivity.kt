package com.momken.health

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momken.health.auth.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessions = AndroidSessionStore(applicationContext)
        val factory = AuthViewModelFactory(AuthRepository(sessions), sessions)
        setContent { val vm: AuthViewModel = viewModel(factory = factory); MomkenHealthTheme { HealthApp(vm) } }
    }
}

private val Ink = Color(0xFF172B4D)
private val Teal = Color(0xFF087E80)
private val Canvas = Color(0xFFF5F8F8)
private val Muted = Color(0xFF657581)

@Composable private fun MomkenHealthTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Teal, onPrimary = Color.White, background = Canvas, surface = Color.White, onSurface = Ink, error = Color(0xFFB42318)), content = content)
}

private enum class HealthPage { HOME, RECORDS, PROFILE }
private fun tr(ar: String, en: String, language: String) = if (language == "ar") ar else en

@Composable private fun HealthApp(vm: AuthViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("momken-health-ui", android.content.Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(preferences.getString("language", "ar") ?: "ar") }
    fun switchLanguage() { language = if (language == "ar") "en" else "ar"; preferences.edit().putString("language", language).apply() }
    var page by remember { mutableStateOf(HealthPage.HOME) }
    val rtl = language == "ar"
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            if (state.step != AuthStep.SIGNED_IN) {
                AuthScreen(state, vm, language) { switchLanguage() } 
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("مُمكِن صحة", "Momken Health", language), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
                            Text(tr("رعايتك الصحية في مكان واحد", "Your health, in one place", language), fontSize = 11.sp, color = Muted)
                        }
                        TextButton(onClick = { switchLanguage() }) { Text(if (language == "ar") "English" else "العربية") }
                    }
                    when (page) {
                        HealthPage.HOME -> DashboardScreen(state, vm, language, onProfile = { page = HealthPage.PROFILE }, onRecords = { page = HealthPage.RECORDS })
                        HealthPage.RECORDS -> RecordsScreen(state, language, onBack = { page = HealthPage.HOME })
                        HealthPage.PROFILE -> ProfileScreen(state, vm, language, onBack = { page = HealthPage.HOME })
                    }
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(selected = page == HealthPage.HOME, onClick = { page = HealthPage.HOME }, icon = { Text("⌂", fontSize = 20.sp) }, label = { Text(tr("الرئيسية", "Home", language)) })
                        NavigationBarItem(selected = page == HealthPage.RECORDS, onClick = { page = HealthPage.RECORDS }, icon = { Text("▤", fontSize = 18.sp) }, label = { Text(tr("السجلات", "Records", language)) })
                        NavigationBarItem(selected = page == HealthPage.PROFILE, onClick = { page = HealthPage.PROFILE }, icon = { Text("◉", fontSize = 18.sp) }, label = { Text(tr("ملفي", "Profile", language)) })
                    }
                }
            }
        }
    }
}

@Composable private fun AuthScreen(state: AuthUiState, vm: AuthViewModel, language: String, onLanguageChange: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onLanguageChange) { Text(if (language == "ar") "العربية" else "English") } }
        Box(Modifier.size(68.dp).background(Teal.copy(alpha = .10f), CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Default.Favorite, null, tint = Teal, modifier = Modifier.size(32.dp)) }
        Spacer(Modifier.height(18.dp)); Text(tr("مُمكِن صحة", "Momken Health", language), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp)); Text(tr("رعايتك الصحية، في مكان واحد", "Your health, in one place", language), fontSize = 14.sp, color = Muted)
        Spacer(Modifier.height(28.dp))
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color.White, shadowElevation = 2.dp) {
            Column(Modifier.padding(22.dp)) {
                when (state.step) {
                    AuthStep.PHONE -> {
                        Text(tr("مرحبًا بك", "Welcome", language), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(8.dp)); Text(tr("أدخل رقم هاتفك للبدء أو للوصول إلى سجلك الصحي.", "Enter your phone number to access your health record.", language), fontSize = 14.sp, color = Muted)
                        Spacer(Modifier.height(22.dp)); Text(tr("رقم الهاتف", "Phone number", language), fontWeight = FontWeight.SemiBold, color = Ink)
                        OutlinedTextField(value = state.phone, onValueChange = vm::onPhoneChanged, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("7XXXXXXXX") }, prefix = { Text("+967") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(14.dp))
                        Spacer(Modifier.height(18.dp)); PrimaryAction(tr("إرسال رمز التحقق", "Send verification code", language), state.loading, vm::requestOtp)
                    }
                    AuthStep.OTP -> {
                        Text(tr("تحقق من رقمك", "Verify your number", language), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(8.dp)); Text(tr("أدخل الرمز المكوّن من 6 أرقام الذي أرسلناه إلى", "Enter the 6-digit code sent to", language) + " ${state.phone}", fontSize = 14.sp, color = Muted)
                        Spacer(Modifier.height(20.dp)); OutlinedTextField(value = state.otp, onValueChange = vm::onOtpChanged, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("000000") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), shape = RoundedCornerShape(14.dp))
                        if (BuildConfig.DEBUG && BuildConfig.DEV_OTP_HINT.isNotBlank()) { Spacer(Modifier.height(12.dp)); Surface(color = Color(0xFFEAF6F3), shape = RoundedCornerShape(12.dp)) { Column(Modifier.fillMaxWidth().padding(12.dp)) { Text(tr("وضع التطوير", "Development mode", language), fontWeight = FontWeight.Bold, color = Teal, fontSize = 12.sp); Text(tr("رمز الاختبار", "Test code", language) + ": ${BuildConfig.DEV_OTP_HINT}", fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 16.sp) } } }
                        Spacer(Modifier.height(18.dp)); PrimaryAction(tr("تأكيد الرمز", "Verify code", language), state.loading, vm::verifyOtp)
                        Spacer(Modifier.height(8.dp)); OutlinedButton(onClick = vm::editPhone, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("تغيير رقم الهاتف", "Change phone number", language)) }
                    }
                    AuthStep.SIGNED_IN -> Unit
                }
                state.error?.let { Spacer(Modifier.height(12.dp)); Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                state.message?.let { Spacer(Modifier.height(12.dp)); Text(localizeMessage(it, language), color = Teal, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(20.dp)); Text(tr("بياناتك الصحية ملكك. لا نشاركها دون موافقتك.", "Your health data belongs to you. We never share it without consent.", language), fontSize = 12.sp, color = Muted, textAlign = TextAlign.Center)
    }
}

@Composable private fun DashboardScreen(state: AuthUiState, vm: AuthViewModel, language: String, onProfile: () -> Unit, onRecords: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Text(tr("مرحبًا ${state.profile.fullName.ifBlank { "بك" }}", "Welcome ${state.profile.fullName.ifBlank { "back" }}", language), fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(tr("إليك نظرة سريعة على صحتك", "Here's your health at a glance", language), color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(18.dp))
        if (state.healthDataLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(tr("مؤشراتك الصحية", "Health indicators", language), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(tr("مؤشر كتلة الجسم", "BMI", language), state.dashboard.bmi?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", tr("كجم/م²", "kg/m²", language), Modifier.weight(1f))
            MetricCard(tr("الوزن", "Weight", language), state.dashboard.weightKg?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", tr("كجم", "kg", language), Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(tr("الطول", "Height", language), state.dashboard.heightCm?.let { "%.0f".format(java.util.Locale.US, it) } ?: "—", tr("سم", "cm", language), Modifier.weight(1f))
            MetricCard(tr("فصيلة الدم", "Blood type", language), state.dashboard.bloodType.ifBlank { "—" }, "", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val heart = state.dashboard.measurements["heart_rate_bpm"]
            val oxygen = state.dashboard.measurements["oxygen_saturation_pct"]
            MetricCard(tr("نبض القلب", "Heart rate", language), heart?.let { "%.0f".format(java.util.Locale.US,it.value) } ?: "—", heart?.unit ?: "bpm", Modifier.weight(1f))
            MetricCard(tr("الأكسجين", "Oxygen", language), oxygen?.let { "%.0f".format(java.util.Locale.US,it.value) } ?: "—", oxygen?.unit ?: "%", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val sys = state.dashboard.measurements["blood_pressure_systolic"]
            val dia = state.dashboard.measurements["blood_pressure_diastolic"]
            val glucose = state.dashboard.measurements["blood_glucose_mmol"]
            MetricCard(tr("ضغط الدم", "Blood pressure", language), if(sys!=null && dia!=null) "${sys.value.toInt()}/${dia.value.toInt()}" else "—", "mmHg", Modifier.weight(1f))
            MetricCard(tr("سكر الدم", "Blood glucose", language), glucose?.let { "%.1f".format(java.util.Locale.US,it.value) } ?: "—", glucose?.unit ?: "mmol/L", Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp)); Text(tr("ملخصك الصحي", "Health summary", language), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
        Spacer(Modifier.height(10.dp)); InfoCard(tr("الحساسية", "Allergies", language), state.dashboard.allergies.ifBlank { tr("لم تتم إضافة معلومات", "No information added", language) })
        Spacer(Modifier.height(8.dp)); InfoCard(tr("الحالات الصحية", "Health conditions", language), state.dashboard.conditions.ifBlank { tr("لم تتم إضافة معلومات", "No information added", language) })
        Spacer(Modifier.height(20.dp)); Text(tr("سجلاتك الطبية", "Medical records", language), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
        Spacer(Modifier.height(8.dp)); InfoCard(tr("إجمالي السجلات", "Total records", language), "${state.dashboard.medicalRecordCount}")
        Spacer(Modifier.height(10.dp)); Button(onClick = onRecords, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("عرض جميع السجلات", "View all records", language)) }
        Spacer(Modifier.height(8.dp)); OutlinedButton(onClick = onProfile, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("إكمال الملف الصحي", "Complete health profile", language)) }
        Spacer(Modifier.height(12.dp)); Text(tr("المؤشرات المعروضة مبنية على البيانات المسجلة، وليست تشخيصًا طبيًا.", "Displayed indicators are based on recorded data and are not a medical diagnosis.", language), fontSize = 11.sp, color = Muted)
        state.error?.let { Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(12.dp)); OutlinedButton(onClick = vm::signOut, modifier = Modifier.fillMaxWidth()) { Text(tr("تسجيل الخروج", "Sign out", language)) }
    }
}

@Composable private fun MetricCard(title: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = Color.White, shadowElevation = 1.dp) {
        Column(Modifier.padding(16.dp)) { Text(title, color = Muted, fontSize = 12.sp); Spacer(Modifier.height(8.dp)); Row(verticalAlignment = Alignment.Bottom) { Text(value, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Teal); if (unit.isNotBlank()) { Spacer(Modifier.width(5.dp)); Text(unit, fontSize = 10.sp, color = Muted) } } }
    }
}

@Composable private fun InfoCard(title: String, value: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), color = Color.White) { Column(Modifier.padding(14.dp)) { Text(title, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp); Spacer(Modifier.height(5.dp)); Text(value, color = Muted, fontSize = 13.sp) } }
}

@Composable private fun RecordsScreen(state: AuthUiState, language: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        TextButton(onClick = onBack) { Text(tr("العودة للرئيسية", "Back to home", language)) }
        Text(tr("السجلات الطبية", "Medical records", language), fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(tr("السجلات المرتبطة بحسابك الصحي", "Records linked to your health account", language), color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        if (state.healthDataLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.records.isEmpty() && !state.healthDataLoading) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = Color.White) { Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("▤", fontSize = 34.sp, color = Teal); Spacer(Modifier.height(10.dp)); Text(tr("لا توجد سجلات طبية بعد", "No medical records yet", language), fontWeight = FontWeight.Bold, color = Ink); Text(tr("ستظهر هنا نتائج المختبر والزيارات والوصفات عند إضافتها إلى ملفك.", "Lab results, visits and prescriptions will appear here when added to your record.", language), color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center) } }
        }
        state.records.forEach { record ->
            Surface(Modifier.fillMaxWidth().padding(bottom = 10.dp), shape = RoundedCornerShape(16.dp), color = Color.White) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Text(record.title, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Ink); Text(record.date, color = Teal, fontSize = 11.sp) }
                    Spacer(Modifier.height(6.dp)); Text(recordTypeLabel(record.recordType, language), color = Muted, fontSize = 12.sp)
                    if (record.facility.isNotBlank()) Text(record.facility, color = Muted, fontSize = 12.sp)
                    if (record.clinician.isNotBlank()) Text(record.clinician, color = Muted, fontSize = 12.sp)
                    if (record.summary.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(record.summary, color = Ink, fontSize = 13.sp) }
                }
            }
        }
        state.error?.let { Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
    }
}

@Composable private fun ProfileScreen(state: AuthUiState, vm: AuthViewModel, language: String, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        TextButton(onClick = onBack) { Text(tr("العودة للرئيسية", "Back to home", language)) }
        Text(tr("ملفي الصحي", "My health profile", language), fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(tr("معلوماتك الأساسية والطبية", "Your personal and medical information", language), color = Muted, fontSize = 13.sp)
        if (state.profileLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        ProfileField(tr("الاسم الكامل", "Full name", language), state.profile.fullName) { v -> vm.updateProfile { it.copy(fullName = v) } }
        ProfileField(tr("تاريخ الميلاد (YYYY-MM-DD)", "Date of birth (YYYY-MM-DD)", language), state.profile.dateOfBirth) { v -> vm.updateProfile { it.copy(dateOfBirth = v) } }
        ProfileField(tr("الجنس (female / male / other)", "Sex (female / male / other)", language), state.profile.sex) { v -> vm.updateProfile { it.copy(sex = v) } }
        ProfileField(tr("فصيلة الدم", "Blood type", language), state.profile.bloodType) { v -> vm.updateProfile { it.copy(bloodType = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Box(Modifier.weight(1f)) { ProfileField(tr("الطول (سم)", "Height (cm)", language), state.profile.heightCm) { v -> vm.updateProfile { it.copy(heightCm = v) } } }; Box(Modifier.weight(1f)) { ProfileField(tr("الوزن (كجم)", "Weight (kg)", language), state.profile.weightKg) { v -> vm.updateProfile { it.copy(weightKg = v) } } } }
        ProfileField(tr("اسم جهة اتصال الطوارئ", "Emergency contact name", language), state.profile.emergencyContactName) { v -> vm.updateProfile { it.copy(emergencyContactName = v) } }
        ProfileField(tr("هاتف جهة اتصال الطوارئ", "Emergency contact phone", language), state.profile.emergencyContactPhone) { v -> vm.updateProfile { it.copy(emergencyContactPhone = v) } }
        ProfileField(tr("الحساسية", "Allergies", language), state.profile.allergies) { v -> vm.updateProfile { it.copy(allergies = v) } }
        ProfileField(tr("الحالات والأمراض المزمنة", "Conditions and chronic diseases", language), state.profile.conditions) { v -> vm.updateProfile { it.copy(conditions = v) } }
        Spacer(Modifier.height(12.dp)); PrimaryAction(tr("حفظ الملف الصحي", "Save health profile", language), state.profileLoading, vm::saveProfile)
        state.message?.let { Text(localizeMessage(it, language), color = Teal, fontSize = 12.sp) }; state.error?.let { Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
    }
}

@Composable private fun PrimaryAction(label: String, loading: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !loading, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Teal)) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable private fun ProfileField(label: String, value: String, onValueChange: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold, color = Ink, fontSize = 13.sp); Spacer(Modifier.height(5.dp))
        OutlinedTextField(value = value, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp), textStyle = MaterialTheme.typography.bodyMedium)
    }
}

private fun localizeError(message: String, language: String): String {
    if (language == "ar") return message
    return when {
        message.contains("رقم الهاتف") -> "Please enter a valid phone number."
        message.contains("رمز التحقق") || message.contains("رمزًا") -> "The verification code is invalid or expired."
        message.contains("الاتصال") || message.contains("الخادم") -> "Unable to connect to the server. Please try again."
        message.contains("تحميل") -> "Unable to load your health data."
        message.contains("حفظ") -> "Unable to save your health profile."
        message.contains("محاولات") -> "Too many attempts. Please try again later."
        else -> "Something went wrong. Please try again."
    }
}

private fun recordTypeLabel(type: String, language: String): String {
    if (language == "en") return type.replaceFirstChar { it.uppercase() }
    return when(type) { "visit" -> "زيارة طبية"; "lab" -> "تحليل مخبري"; "imaging" -> "تصوير طبي"; "prescription" -> "وصفة طبية"; "vaccination" -> "تطعيم"; "discharge" -> "ملخص خروج"; else -> "سجل طبي آخر" }
}
private fun localizeMessage(message: String, language: String): String {
    if (language == "ar") return message
    return when {
        message.contains("تم قبول طلب التحقق") -> "Verification request accepted."
        message.contains("تم تسجيل الدخول") -> "Signed in successfully."
        message.contains("تم حفظ ملفك الصحي") -> "Your health profile has been saved."
        else -> message
    }
}

