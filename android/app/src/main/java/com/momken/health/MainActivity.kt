package com.momken.health

import android.os.Bundle
import android.app.Activity
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ArrowOutward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Medication
import com.momken.health.ui.DrugCatalogScreen
import com.momken.health.ui.DrugAdminScreen
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import com.momken.health.auth.*
import com.momken.health.ui.HealthIconTile
import com.momken.health.features.HealthFeatureHub
import com.momken.health.features.HealthFeatureDetail
import com.momken.health.ui.SettingsScreen
import com.momken.health.ui.ActivityScreen
import com.momken.health.ui.HealthModalSheet
import com.momken.health.ui.HealthChoiceField
import com.momken.health.ui.HealthSectionTitle
import com.momken.health.ui.HealthTextField
import com.momken.health.ui.HealthTokens
import com.momken.health.ui.TimelineMeasurement
import com.momken.health.ui.trustedTimelineMeasurements
import com.momken.health.ui.filterMedicalRecords
import com.momken.health.ui.isValidOptionalIsoDate
import com.momken.health.ui.shouldShowWhatsNew
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessions = AndroidSessionStore(applicationContext)
        val factory = AuthViewModelFactory(AuthRepository(sessions), sessions)
        setContent {
            val vm: AuthViewModel = viewModel(factory = factory)
            val prefs = remember { getSharedPreferences("momken-health-ui", MODE_PRIVATE) }
            var dark by remember { mutableStateOf(prefs.getBoolean("dark-theme", false)) }
            MomkenHealthTheme(dark) { SplashGate { HealthApp(vm, dark, onThemeChange = { dark = it; prefs.edit().putBoolean("dark-theme", it).apply() }) } }
        }
    }
}

private fun tr(ar: String, en: String, language: String) = if (language == "ar") ar else en

@Composable
private fun MomkenHealthTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFF72D5CE), onPrimary = Color(0xFF003735),
        secondary = Color(0xFF075D60), onSecondary = Color.White,
        background = Color(0xFF101918), onBackground = Color(0xFFE5F1EE),
        surface = Color(0xFF182321), onSurface = Color(0xFFE5F1EE),
        surfaceVariant = Color(0xFF263936), onSurfaceVariant = Color(0xFFB5C9C4),
        outline = Color(0xFF536D67), tertiaryContainer = Color(0xFF263D39),
        secondaryContainer = Color(0xFF493B27), error = Color(0xFFFFB4AB)
    ) else lightColorScheme(
        primary = Color(0xFF087E80), onPrimary = Color.White, secondary = Color(0xFF075D60),
        background = Color(0xFFF4F7F6), onBackground = Color(0xFF183331), surface = Color.White, onSurface = Color(0xFF183331),
        surfaceVariant = Color(0xFFE8F3F1), onSurfaceVariant = Color(0xFF607471), outline = Color(0xFFDCE6E3),
        tertiaryContainer = Color(0xFFEEF3F8), secondaryContainer = Color(0xFFFAF3E8), error = Color(0xFFB42318)
    )
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            window.statusBarColor = scheme.background.toArgb()
            window.navigationBarColor = scheme.background.toArgb()
            WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = !dark
            WindowInsetsControllerCompat(window, view).isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography().let { base ->
            val plex = FontFamily(
                Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
                Font(R.font.ibm_plex_sans_arabic_medium, FontWeight.Medium),
                Font(R.font.ibm_plex_sans_arabic_semibold, FontWeight.SemiBold),
                Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
            )
            base.copy(
                displayLarge = base.displayLarge.copy(fontFamily = plex),
                displayMedium = base.displayMedium.copy(fontFamily = plex),
                displaySmall = base.displaySmall.copy(fontFamily = plex),
                headlineLarge = base.headlineLarge.copy(fontFamily = plex, fontWeight = FontWeight.Bold),
                headlineMedium = base.headlineMedium.copy(fontFamily = plex, fontWeight = FontWeight.Bold),
                headlineSmall = base.headlineSmall.copy(fontFamily = plex),
                titleLarge = base.titleLarge.copy(fontFamily = plex, fontWeight = FontWeight.Bold),
                titleMedium = base.titleMedium.copy(fontFamily = plex),
                titleSmall = base.titleSmall.copy(fontFamily = plex),
                bodyLarge = base.bodyLarge.copy(fontFamily = plex, lineHeight = 26.sp),
                bodyMedium = base.bodyMedium.copy(fontFamily = plex, lineHeight = 23.sp),
                bodySmall = base.bodySmall.copy(fontFamily = plex),
                labelLarge = base.labelLarge.copy(fontFamily = plex),
                labelMedium = base.labelMedium.copy(fontFamily = plex),
                labelSmall = base.labelSmall.copy(fontFamily = plex)
            )
        },
        content = content
    )
}

@Composable
private fun SplashGate(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(620)
        visible = false
    }
    if (visible) {
        SplashScreen()
    } else {
        content()
    }
}

@Composable
private fun SplashScreen() {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(92.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(42.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text("مُمكِن صحة", color = MaterialTheme.colorScheme.onSurface, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text("Momken Health", color = MaterialTheme.colorScheme.primary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text("صحتك، بصورة أوضح", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            Spacer(Modifier.height(34.dp))
            LinearProgressIndicator(
                Modifier.width(72.dp).height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}

private enum class HealthPage { HOME, RECORDS, PROFILE, SERVICES, FEATURE, SETTINGS, ACTIVITY, DRUGS, DRUG_ADMIN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthApp(vm: AuthViewModel, darkTheme: Boolean, onThemeChange: (Boolean) -> Unit) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("momken-health-ui", android.content.Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(preferences.getString("language", "ar") ?: "ar") }
    var page by remember { mutableStateOf(HealthPage.HOME) }
    val routeStack = remember { mutableStateListOf(HealthPage.HOME) }
    var confirmExit by remember { mutableStateOf(false) }
    fun navigate(destination: HealthPage) {
        if (destination != page) { routeStack.add(destination); page = destination }
    }
    fun goBack() {
        if (routeStack.size > 1) { routeStack.removeAt(routeStack.lastIndex); page = routeStack.last() }
        else confirmExit = true
    }
    var selectedFeatureId by remember { mutableStateOf("appointments") }
    var showWhatsNew by remember { mutableStateOf(false) }
    val currentVersion = BuildConfig.VERSION_NAME
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun switchLanguage() {
        language = if (language == "ar") "en" else "ar"
        preferences.edit().putString("language", language).apply()
    }
    fun dismissWhatsNew() {
        preferences.edit().putString("whats-new-seen-version", currentVersion).apply()
        showWhatsNew = false
    }

    LaunchedEffect(state.step) {
        if (state.step == AuthStep.SIGNED_IN) {
            showWhatsNew = shouldShowWhatsNew(
                preferences.getString("whats-new-seen-version", null),
                currentVersion
            )
        } else {
            showWhatsNew = false
        }
    }

    BackHandler(enabled = state.step == AuthStep.SIGNED_IN) { goBack() }
    val rtl = language == "ar"
    CompositionLocalProvider(LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                if (state.step != AuthStep.SIGNED_IN) {
                    AuthScreen(state, vm, language, ::switchLanguage)
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (page != HealthPage.HOME) IconButton(onClick = { goBack() }) { Icon(Icons.Default.ArrowBack, contentDescription = tr("رجوع", "Back", language)) }
                            Text("Momken Health", Modifier.weight(1f).padding(start = 8.dp), color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { navigate(HealthPage.SERVICES) }) { Icon(Icons.Default.HealthAndSafety, contentDescription = tr("الخدمات", "Services", language)) }
                            IconButton(onClick = { navigate(HealthPage.DRUGS) }) { Icon(Icons.Default.Medication, contentDescription = tr("قاعدة الأدوية", "Drug catalog", language)) }
                            IconButton(onClick = { navigate(HealthPage.ACTIVITY) }) { Icon(Icons.Default.EventNote, contentDescription = tr("سجل النشاط", "Activity", language)) }
                            IconButton(onClick = { navigate(HealthPage.DRUG_ADMIN) }) { Icon(Icons.Default.AdminPanelSettings, contentDescription = tr("إدارة الأدوية", "Drug administration", language)) }
                            IconButton(onClick = { navigate(HealthPage.SETTINGS) }) { Icon(Icons.Default.Settings, contentDescription = tr("الإعدادات", "Settings", language)) }
                        }
                        Box(Modifier.weight(1f)) {
                            when (page) {
                                HealthPage.HOME -> DashboardScreen(
                                    state, language,
                                    onSignOut = { confirmExit = true },
                                    onProfile = { navigate(HealthPage.PROFILE) },
                                    onRecords = { navigate(HealthPage.RECORDS) },
                                    onLanguageChange = ::switchLanguage
                                )
                                HealthPage.RECORDS -> RecordsScreen(state, language, ::switchLanguage)
                                HealthPage.SERVICES -> HealthFeatureHub(language) { featureId -> selectedFeatureId = featureId; navigate(HealthPage.FEATURE) }
                                HealthPage.FEATURE -> HealthFeatureDetail(selectedFeatureId, language, state.session?.accessToken.orEmpty()) { goBack() }
                                HealthPage.SETTINGS -> SettingsScreen(language, darkTheme = darkTheme, onThemeChange = onThemeChange, onLanguageChange = ::switchLanguage, onSignOut = { confirmExit = true })
                                HealthPage.ACTIVITY -> ActivityScreen(language, state.session?.accessToken.orEmpty())
                                HealthPage.DRUGS -> DrugCatalogScreen(language, state.session?.accessToken.orEmpty())
                                HealthPage.DRUG_ADMIN -> DrugAdminScreen(language, state.session?.accessToken.orEmpty()) { goBack() }
                                HealthPage.PROFILE -> ProfileScreen(
                                    state, language,
                                    onLanguageChange = ::switchLanguage,
                                    onProfileChange = { updated -> vm.updateProfile { updated } },
                                    onSave = vm::saveProfile
                                )
                            }
                        }
                    }
                }

                if (confirmExit) AlertDialog(
                    onDismissRequest = { confirmExit = false },
                    title = { Text(tr("تأكيد الخروج", "Confirm exit", language)) },
                    text = { Text(tr("هل تريد تسجيل الخروج من حسابك؟", "Do you want to sign out of your account?", language)) },
                    confirmButton = { TextButton(onClick = { confirmExit = false; vm.signOut() }) { Text(tr("تسجيل الخروج", "Sign out", language)) } },
                    dismissButton = { TextButton(onClick = { confirmExit = false }) { Text(tr("إلغاء", "Cancel", language)) } }
                )

                if (showWhatsNew && state.step == AuthStep.SIGNED_IN) {
                    HealthModalSheet(tr("ما الجديد", "What’s new", language), onDismiss = ::dismissWhatsNew) {
                        WhatsNewSheet(language, onContinue = ::dismissWhatsNew)
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthScreen(state: AuthUiState, vm: AuthViewModel, language: String, onLanguageChange: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onLanguageChange) { Text(if (language == "ar") "English" else "العربية") }
        }
        Box(Modifier.size(72.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Favorite, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(tr("مُمكِن صحة", "Momken Health", language), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(tr("رعايتك الصحية، في مكان واحد", "Your health, in one place", language), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(HealthTokens.RadiusLarge), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(Modifier.padding(22.dp)) {
                when (state.step) {
                    AuthStep.PHONE -> {
                        Text(tr("مرحبًا بك", "Welcome", language), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text(tr("أدخل رقم هاتفك للوصول إلى سجلك الصحي بأمان.", "Enter your phone number to securely access your health record.", language), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(22.dp))
                        HealthTextField(
                            label = tr("رقم الهاتف", "Phone number", language),
                            value = state.phone,
                            onValueChange = vm::onPhoneChanged,
                            placeholder = "7XXXXXXXX",
                            supportingText = tr("رمز اليمن +967", "Yemen country code +967", language),
                            keyboardType = KeyboardType.Phone
                        )
                        PrimaryAction(tr("إرسال رمز التحقق", "Send verification code", language), state.loading, vm::requestOtp)
                    }
                    AuthStep.OTP -> {
                        Text(tr("تحقق من رقمك", "Verify your number", language), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text(tr("أدخل الرمز المكوّن من 6 أرقام المرسل إلى", "Enter the 6-digit code sent to", language) + " ${state.phone}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(20.dp))
                        HealthTextField(
                            label = tr("رمز التحقق", "Verification code", language),
                            value = state.otp,
                            onValueChange = vm::onOtpChanged,
                            placeholder = "000000",
                            keyboardType = KeyboardType.NumberPassword
                        )
                        if (BuildConfig.DEBUG && BuildConfig.DEV_OTP_HINT.isNotBlank()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(HealthTokens.RadiusSmall)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(tr("وضع التطوير", "Development mode", language), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                                    Text(tr("رمز الاختبار", "Test code", language) + ": ${BuildConfig.DEV_OTP_HINT}", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        PrimaryAction(tr("تأكيد الرمز", "Verify code", language), state.loading, vm::verifyOtp)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = vm::editPhone, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                            Text(tr("تغيير رقم الهاتف", "Change phone number", language))
                        }
                    }
                    AuthStep.SIGNED_IN -> Unit
                }
                state.error?.let { Spacer(Modifier.height(12.dp)); Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
                state.message?.let { Spacer(Modifier.height(12.dp)); Text(localizeMessage(it, language), color = MaterialTheme.colorScheme.primary, fontSize = 13.sp) }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            tr("بياناتك الصحية ملكك. لا نشاركها دون موافقتك.", "Your health data belongs to you. We never share it without consent.", language),
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DashboardScreen(state: AuthUiState, language: String, onSignOut: () -> Unit, onProfile: () -> Unit, onRecords: () -> Unit, onLanguageChange: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("مساحتك الصحية", "Your health space", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(state.profile.fullName.ifBlank { tr("مرحبًا بك", "Welcome", language) }, color = MaterialTheme.colorScheme.onSurface, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text(tr("كل ما يهم صحتك، بوضوح وخصوصية.", "A clearer, more private view of your health.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            TextButton(onClick = onLanguageChange, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (language == "ar") "EN" else "ع", fontWeight = FontWeight.Bold)
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Text(state.profile.fullName.firstOrNull()?.uppercase() ?: "♥", color = MaterialTheme.colorScheme.primary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        HealthOverviewCard(state, language)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthSectionTitle(tr("مساراتك الصحية", "Your health shortcuts", language), modifier = Modifier.weight(1f))
            TextButton(onClick = onProfile) { Text(tr("الملف الصحي", "Profile", language), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickActionCard(tr("السجلات الطبية", "Medical records", language), state.dashboard.medicalRecordCount.toString() + tr(" سجل محفوظ", " records", language), "▤", Modifier.weight(1f), onRecords)
            QuickActionCard(tr("ملفي الصحي", "Health profile", language), tr("بياناتك الأساسية", "Your personal details", language), "◉", Modifier.weight(1f), onProfile)
        }
        Spacer(Modifier.height(25.dp))
        HealthSectionTitle(tr("مؤشراتك الصحية", "Health indicators", language), trailing = {
            Text(tr("آخر قيمة مسجلة", "Latest recorded", language), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        })
        Spacer(Modifier.height(5.dp))
        Text(tr("تظهر القيم عند توفر قياس مسجل.", "Values appear when a measurement is available.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Spacer(Modifier.height(13.dp))
        val heart = state.dashboard.measurements["heart_rate_bpm"]
        val oxygen = state.dashboard.measurements["oxygen_saturation_pct"]
        val sys = state.dashboard.measurements["blood_pressure_systolic"]
        val dia = state.dashboard.measurements["blood_pressure_diastolic"]
        val glucose = state.dashboard.measurements["blood_glucose_mmol"]
        if (state.healthDataLoading && state.dashboard.measurements.isEmpty()) MetricSkeletonGrid()
        else {
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                MetricCard(tr("نبض القلب", "Heart rate", language), heart?.let { "%.0f".format(java.util.Locale.US, it.value) } ?: "—", heart?.unit ?: "bpm", "♥", MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f))
                MetricCard(tr("تشبع الأكسجين", "Oxygen saturation", language), oxygen?.let { "%.0f".format(java.util.Locale.US, it.value) } ?: "—", oxygen?.unit ?: "%", "O₂", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                val pressure = if (sys != null && dia != null) sys.value.toInt().toString() + "/" + dia.value.toInt().toString() else "—"
                MetricCard(tr("ضغط الدم", "Blood pressure", language), pressure, "mmHg", "↕", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                MetricCard(tr("سكر الدم", "Blood glucose", language), glucose?.let { "%.1f".format(java.util.Locale.US, it.value) } ?: "—", glucose?.unit ?: "mmol/L", "◌", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f))
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                MetricCard(tr("الطول", "Height", language), state.dashboard.heightCm?.let { "%.0f".format(java.util.Locale.US, it) } ?: "—", tr("سم", "cm", language), "↕", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
                MetricCard(tr("الوزن", "Weight", language), state.dashboard.weightKg?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", tr("كجم", "kg", language), "⚖", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
            }
        }
        val timeline = trustedTimelineMeasurements(state.dashboard.measurementHistory.map { TimelineMeasurement(it.metric, it.value, it.unit, it.measuredAt, it.source) })
        if (timeline.isNotEmpty()) {
            Spacer(Modifier.height(25.dp))
            MeasurementTimelineCard(timeline, language)
        }
        Spacer(Modifier.height(25.dp))
        HealthSectionTitle(tr("معلومات صحية مهمة", "Important health information", language))
        Spacer(Modifier.height(12.dp))
        SummaryCard("!", tr("الحساسية", "Allergies", language), state.dashboard.allergies.ifBlank { tr("لم تتم إضافة معلومات بعد", "No information added yet", language) }, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
        Spacer(Modifier.height(10.dp))
        SummaryCard("+", tr("الحالات الصحية", "Health conditions", language), state.dashboard.conditions.ifBlank { tr("لم تتم إضافة معلومات بعد", "No information added yet", language) }, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.tertiaryContainer)
        Spacer(Modifier.height(16.dp))
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                HealthIconTile("盾", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("خصوصيتك أولويتنا", "Your privacy comes first", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(tr("تعرض هذه الشاشة المعلومات المسجلة في ملفك فقط، ولا تقدم تشخيصًا طبيًا.", "This screen displays information recorded in your profile and does not provide a medical diagnosis.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 19.sp)
                }
            }
        }
        state.error?.let { Spacer(Modifier.height(12.dp)); Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) { Text(tr("تسجيل الخروج", "Sign out", language)) }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun MetricSkeletonGrid() {
    repeat(3) { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(2) {
                Surface(Modifier.weight(1f).height(94.dp), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.fillMaxWidth(.52f).height(10.dp).background(MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)))
                        Box(Modifier.fillMaxWidth(.34f).height(22.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp)))
                    }
                }
            }
        }
        if (row != 2) Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MeasurementTimelineCard(items: List<TimelineMeasurement>, language: String) {
    val labels = mapOf(
        "heart_rate_bpm" to tr("نبض القلب", "Heart rate", language),
        "oxygen_saturation_pct" to tr("الأكسجين", "Oxygen saturation", language),
        "blood_pressure_systolic" to tr("ضغط الدم الانقباضي", "Systolic pressure", language),
        "blood_pressure_diastolic" to tr("ضغط الدم الانبساطي", "Diastolic pressure", language),
        "blood_glucose_mmol" to tr("سكر الدم", "Blood glucose", language),
        "temperature_c" to tr("درجة الحرارة", "Temperature", language)
    )
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(tr("السجل الزمني للقياسات", "Measurement timeline", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(tr("قياسات مؤرخة من مصدر موثّق فقط", "Dated measurements from verified sources only", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))
            items.take(6).forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(labels[item.metric] ?: item.metric.replace('_', ' '), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(item.measuredAt.replace('T', ' ').take(16), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                    Text("${"%.1f".format(java.util.Locale.US, item.value)} ${item.unit}", color = MaterialTheme.colorScheme.secondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                if (index != items.take(6).lastIndex) Spacer(Modifier.height(11.dp))
            }
        }
    }
}

@Composable
private fun HealthOverviewCard(state: AuthUiState, language: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.secondary) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("ملخصك الصحي", "Your health overview", language), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(tr("نظرة سريعة على بياناتك المسجلة", "A quick look at your recorded information", language), color = Color.White.copy(alpha = .82f), fontSize = 12.sp)
                }
                Surface(color = Color.White.copy(alpha = .14f), shape = CircleShape) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }
                }
            }
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text(tr("مؤشر كتلة الجسم", "Body mass index", language), color = Color.White.copy(alpha = .76f), fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(state.dashboard.bmi?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text("kg/m²", color = Color.White.copy(alpha = .76f), fontSize = 11.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(tr("السجلات الطبية", "Medical records", language), color = Color.White.copy(alpha = .76f), fontSize = 12.sp)
                    Text(state.dashboard.medicalRecordCount.toString(), color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(17.dp))
            HorizontalDivider(color = Color.White.copy(alpha = .18f))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("بياناتك الصحية محفوظة في ملفك", "Your health information is kept in your profile", language), color = Color.White.copy(alpha = .86f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun QuickActionCard(title: String, subtitle: String, glyph: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HealthIconTile(glyph, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.ArrowOutward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, unit: String, glyph: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HealthIconTile(glyph, MaterialTheme.colorScheme.primary, tint)
                Spacer(Modifier.width(8.dp))
                Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2)
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                if (unit.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    Text(unit, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(glyph: String, title: String, value: String, tint: Color, background: Color) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            HealthIconTile(glyph, tint, background)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordsScreen(state: AuthUiState, language: String, onLanguageChange: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("all") }
    var selectedRecord by remember { mutableStateOf<MedicalRecord?>(null) }
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val visibleRecords = remember(state.records, query, selectedType) {
        filterMedicalRecords(state.records, query, selectedType)
    }
    val filters = listOf(
        "all" to tr("الكل", "All", language),
        "visit" to tr("الزيارات", "Visits", language),
        "lab" to tr("التحاليل", "Labs", language),
        "imaging" to tr("التصوير", "Imaging", language),
        "prescription" to tr("الوصفات", "Prescriptions", language),
        "vaccination" to tr("التطعيمات", "Vaccines", language),
        "discharge" to tr("ملخص الخروج", "Discharge", language)
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp)) {
        PageHeading(
            title = tr("السجلات الطبية", "Medical records", language),
            subtitle = tr("تاريخك الصحي ومستنداتك في مكان واحد", "Your health history and documents, in one place", language),
            language = language,
            onLanguageChange = onLanguageChange
        )
        Spacer(Modifier.height(20.dp))
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.secondary
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(15.dp), color = Color.White.copy(alpha = .14f)) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = Color.White, modifier = Modifier.padding(12.dp).size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("ملفك الطبي", "Your medical archive", language), color = Color.White.copy(alpha = .88f), fontSize = 12.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(state.records.size.toString(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(tr("سجل مرتبط بحسابك", "records linked to your account", language), color = Color.White.copy(alpha = .88f), fontSize = 11.sp)
                }
                if (state.healthDataLoading) CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.surface, strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(22.dp))
        HealthSectionTitle(tr("ابحث واستكشف", "Find a record", language))
        Spacer(Modifier.height(10.dp))
        HealthTextField(
            label = tr("البحث في السجلات", "Search records", language),
            value = query,
            onValueChange = { query = it },
            placeholder = tr("اسم التحليل أو الجهة الطبية...", "Record, test or facility...", language)
        )
        Text(tr("تصفية حسب النوع", "Filter by type", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            filters.forEach { (key, label) ->
                FilterChip(
                    selected = selectedType == key,
                    onClick = { selectedType = key },
                    label = { Text(label) },
                    leadingIcon = if (selectedType == key) ({ Icon(Icons.Filled.CheckCircle, null, Modifier.size(15.dp)) }) else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        selectedLabelColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthSectionTitle(tr("كل السجلات", "All records", language), modifier = Modifier.weight(1f))
            Text("${visibleRecords.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (state.healthDataLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        if (state.records.isEmpty() && !state.healthDataLoading) {
            EmptyRecordsCard(language, noSearchResults = false)
        } else if (visibleRecords.isEmpty() && !state.healthDataLoading) {
            EmptyRecordsCard(language, noSearchResults = true)
        }
        visibleRecords.forEach { record ->
            MedicalRecordCard(record, language) { selectedRecord = record }
            Spacer(Modifier.height(10.dp))
        }
        state.error?.let { Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(12.dp))
    }
    selectedRecord?.let { record ->
        HealthModalSheet(record.title, onDismiss = { selectedRecord = null }) {
            MedicalRecordDetailsSheet(record, language) { selectedRecord = null }
        }
    }
}

@Composable
private fun MedicalRecordCard(record: MedicalRecord, language: String, onClick: () -> Unit) {
    val glyph = when (record.recordType) {
        "visit" -> "visit"
        "lab" -> "lab"
        "imaging" -> "imaging"
        "prescription" -> "prescription"
        "vaccination" -> "vaccination"
        "discharge" -> "discharge"
        else -> "records"
    }
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
            HealthIconTile(glyph, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(record.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                Spacer(Modifier.height(5.dp))
                Text(recordTypeLabel(record.recordType, language), color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                if (record.facility.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(record.facility, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                }
                if (record.summary.isNotBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Text(record.summary, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .82f), fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(record.date, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    if (record.clinician.isNotBlank()) {
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(record.clinician, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            Icon(Icons.Filled.ArrowOutward, contentDescription = tr("عرض التفاصيل", "View details", language), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun MedicalRecordDetailsSheet(record: MedicalRecord, language: String, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
        Text(recordTypeLabel(record.recordType, language), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(record.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        RecordDetailRow(tr("التاريخ", "Date", language), record.date)
        if (record.facility.isNotBlank()) RecordDetailRow(tr("الجهة الطبية", "Facility", language), record.facility)
        if (record.clinician.isNotBlank()) RecordDetailRow(tr("المختص", "Clinician", language), record.clinician)
        if (record.summary.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(tr("التفاصيل", "Details", language), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.background) {
                Text(record.summary, Modifier.padding(14.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, lineHeight = 22.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        PrimaryAction(tr("إغلاق", "Close", language), false, onClose)
    }
}

@Composable
private fun RecordDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Text(value, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptyRecordsCard(language: String, noSearchResults: Boolean) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HealthIconTile(if (noSearchResults) "search" else "records", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
            Spacer(Modifier.height(14.dp))
            Text(
                if (noSearchResults) tr("لا توجد نتائج مطابقة", "No matching records", language)
                else tr("لا توجد سجلات طبية بعد", "No medical records yet", language),
                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(7.dp))
            Text(
                if (noSearchResults) tr("جرّب كلمة أخرى أو غيّر نوع السجل المحدد.", "Try another search or change the selected record type.", language)
                else tr("ستظهر هنا نتائج المختبر والزيارات والوصفات عند إضافتها إلى ملفك.", "Lab results, visits and prescriptions will appear here when added to your record.", language),
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 20.sp
            )
        }
    }
}

@Composable
private fun ProfileScreen(
    state: AuthUiState,
    language: String,
    onLanguageChange: () -> Unit,
    onProfileChange: (PatientProfile) -> Unit,
    onSave: () -> Unit
) {
    val profile = state.profile
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 20.dp)) {
        PageHeading(
            title = tr("ملفي الصحي", "My health profile", language),
            subtitle = tr("معلوماتك الأساسية والطبية بأمان", "Your personal and medical information, securely", language),
            language = language,
            onLanguageChange = onLanguageChange
        )
        Spacer(Modifier.height(20.dp))
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface) {
                    Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(10.dp).size(32.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(profile.fullName.ifBlank { tr("ملفك الصحي", "Your health profile", language) }, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(tr("حدّث معلوماتك لتبقى دقيقة", "Keep your information accurate and up to date", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                if (state.profileLoading) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
            }
        }
        Spacer(Modifier.height(20.dp))
        if (state.profileLoading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)

        ProfileSection("person", tr("المعلومات الشخصية", "Personal information", language), tr("بيانات التعريف الأساسية", "Basic identifying details", language)) {
            HealthTextField(tr("الاسم الكامل", "Full name", language), profile.fullName, onValueChange = { onProfileChange(profile.copy(fullName = it)) })
            HealthTextField(
                tr("تاريخ الميلاد", "Date of birth", language), profile.dateOfBirth,
                { onProfileChange(profile.copy(dateOfBirth = it)) },
                placeholder = "YYYY-MM-DD",
                supportingText = if (isValidOptionalIsoDate(profile.dateOfBirth))
                    tr("استخدم التنسيق سنة-شهر-يوم", "Use year-month-day format", language)
                else tr("أدخل التاريخ بصيغة YYYY-MM-DD", "Enter the date as YYYY-MM-DD", language),
                isError = !isValidOptionalIsoDate(profile.dateOfBirth)
            )
            HealthChoiceField(
                tr("الجنس", "Sex", language), profile.sex,
                listOf("female" to tr("أنثى", "Female", language), "male" to tr("ذكر", "Male", language), "other" to tr("آخر", "Other", language)),
                { onProfileChange(profile.copy(sex = it)) },
                placeholder = tr("اختر الجنس (اختياري)", "Select sex (optional)", language)
            )
            HealthChoiceField(
                tr("فصيلة الدم", "Blood type", language), profile.bloodType,
                listOf("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-").map { it to it },
                { onProfileChange(profile.copy(bloodType = it)) },
                placeholder = tr("اختر فصيلة الدم", "Select blood type", language)
            )
        }
        Spacer(Modifier.height(14.dp))
        ProfileSection("height", tr("القياسات الجسدية", "Body measurements", language), tr("تُستخدم القيم كما أدخلتها دون تقدير", "Values are stored as entered, without estimation", language)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    HealthTextField(tr("الطول (سم)", "Height (cm)", language), profile.heightCm,
                        { onProfileChange(profile.copy(heightCm = it)) }, keyboardType = KeyboardType.Decimal)
                }
                Box(Modifier.weight(1f)) {
                    HealthTextField(tr("الوزن (كجم)", "Weight (kg)", language), profile.weightKg,
                        { onProfileChange(profile.copy(weightKg = it)) }, keyboardType = KeyboardType.Decimal)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        ProfileSection("phone", tr("جهة اتصال الطوارئ", "Emergency contact", language), tr("شخص يمكن التواصل معه عند الحاجة", "Someone who can be contacted when needed", language)) {
            HealthTextField(tr("اسم جهة اتصال الطوارئ", "Emergency contact name", language), profile.emergencyContactName, onValueChange = { onProfileChange(profile.copy(emergencyContactName = it)) })
            HealthTextField(
                tr("هاتف جهة اتصال الطوارئ", "Emergency contact phone", language), profile.emergencyContactPhone,
                { onProfileChange(profile.copy(emergencyContactPhone = it)) }, keyboardType = KeyboardType.Phone
            )
        }
        Spacer(Modifier.height(14.dp))
        ProfileSection("conditions", tr("المعلومات الطبية", "Medical information", language), tr("سجّل المعلومات التي أكدها مختص صحي", "Record information confirmed by a healthcare professional", language)) {
            HealthTextField(
                tr("الحساسية", "Allergies", language), profile.allergies,
                { onProfileChange(profile.copy(allergies = it)) },
                supportingText = tr("اذكر المواد التي أُبلغت بوجود حساسية منها", "List allergies that have been identified for you", language),
                singleLine = false, minLines = 2
            )
            HealthTextField(
                tr("الحالات الصحية", "Health conditions", language), profile.conditions,
                { onProfileChange(profile.copy(conditions = it)) },
                supportingText = tr("أضف الحالات التي تم تشخيصها من مختص صحي", "Add conditions diagnosed by a healthcare professional", language),
                singleLine = false, minLines = 2
            )
        }
        Spacer(Modifier.height(18.dp))
        PrimaryAction(
            tr("حفظ الملف الصحي", "Save health profile", language),
            state.profileLoading, onSave,
            enabled = isValidOptionalIsoDate(profile.dateOfBirth)
        )
        state.message?.let { Spacer(Modifier.height(10.dp)); Text(localizeMessage(it, language), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp) }
        state.error?.let { Spacer(Modifier.height(10.dp)); Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PageHeading(title: String, subtitle: String, language: String, onLanguageChange: () -> Unit) {
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
        }
        TextButton(onClick = onLanguageChange, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (language == "ar") "EN" else "ع", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProfileSection(icon: String, title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HealthIconTile(icon, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(15.dp))
            content()
        }
    }
}

@Composable
private fun WhatsNewSheet(language: String, onContinue: () -> Unit) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("ما الجديد؟", "What's new?", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(tr("تعرّف على أحدث تحسينات مُمكِن صحة", "A quick look at the latest Momken Health improvements", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) {
                Text("0.2.2", Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        WhatsNewRow("home", tr("رئيسية أوضح", "A clearer home", language), tr("هيكل تحميل هادئ وبطاقات أوضح دون عرض بيانات غير متوفرة.", "Calm loading skeletons and clearer cards without inventing missing data.", language))
        Spacer(Modifier.height(15.dp))
        WhatsNewRow("info", tr("سجل زمني موثوق", "Verified measurement timeline", language), tr("يعرض القياسات المؤرخة من مصادر سريرية أو مزود موثّق أو جهاز موثّق فقط.", "Shows dated measurements only from clinical, provider-verified or device-verified sources.", language))
        Spacer(Modifier.height(15.dp))
        WhatsNewRow("records", tr("السجلات الطبية", "Medical records", language), tr("عرض الزيارات والتحاليل والوصفات والوثائق المرتبطة بملفك.", "View visits, lab results, prescriptions and documents linked to your profile.", language))
        Spacer(Modifier.height(15.dp))
        WhatsNewRow("edit", tr("نماذج أسهل", "Simpler forms", language), tr("اختيارات منظمة للجنس وفصيلة الدم مع تنبيه لتنسيق تاريخ الميلاد.", "Structured sex and blood type choices with date format guidance.", language))
        Spacer(Modifier.height(15.dp))
        WhatsNewRow("records", tr("تفاصيل السجل", "Record details", language), tr("اضغط على أي سجل لعرض تفاصيله في نافذة سفلية سهلة الإغلاق.", "Tap any record to inspect its details in a dismissible bottom sheet.", language))
        Spacer(Modifier.height(15.dp))
        WhatsNewRow("language", tr("العربية والإنجليزية", "Arabic and English", language), tr("تحسين تجربة الاتجاه من اليمين إلى اليسار ومن اليسار إلى اليمين.", "Improved right-to-left and left-to-right experiences.", language))
        Spacer(Modifier.height(24.dp))
        PrimaryAction(tr("متابعة", "Continue", language), false, onContinue)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun WhatsNewRow(glyph: String, title: String, description: String) {
    Row(verticalAlignment = Alignment.Top) {
        HealthIconTile(glyph, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.surfaceVariant)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(description, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun PrimaryAction(label: String, loading: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = !loading && enabled,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.surface, strokeWidth = 2.dp)
        else Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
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
    return when (type) {
        "visit" -> "زيارة طبية"
        "lab" -> "تحليل مخبري"
        "imaging" -> "تصوير طبي"
        "prescription" -> "وصفة طبية"
        "vaccination" -> "تطعيم"
        "discharge" -> "ملخص خروج"
        else -> "سجل طبي آخر"
    }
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


@Preview(name = "Medical records · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun MedicalRecordsScreenPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            RecordsScreen(AuthUiState(), language = "ar", onLanguageChange = {})
        }
    }
}

@Preview(name = "Health profile · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HealthProfileScreenPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ProfileScreen(
                state = AuthUiState(),
                language = "ar",
                onLanguageChange = {},
                onProfileChange = {},
                onSave = {}
            )
        }
    }
}

@Preview(name = "Medical records · English", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun MedicalRecordsScreenEnglishPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            RecordsScreen(AuthUiState(), language = "en", onLanguageChange = {})
        }
    }
}


@Preview(name = "Home dashboard · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun HomeDashboardScreenPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            DashboardScreen(
                state = AuthUiState(),
                language = "ar",
                onSignOut = {},
                onProfile = {},
                onRecords = {},
                onLanguageChange = {}
            )
        }
    }
}
