package com.momken.health

import android.os.Bundle
import android.app.Activity
import android.content.Intent
import android.content.Context
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Apps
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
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
import com.momken.health.ui.AppleHealthMetricCard
import com.momken.health.ui.HealthIconTile
import com.momken.health.features.HealthFeatureHub
import com.momken.health.features.HealthFeatureDetail
import com.momken.health.features.LocalHealthOperationFeedback
import com.momken.health.features.healthOperationFeedback
import com.momken.health.features.healthFeatureTitle
import com.momken.health.planner.PlannerScreen
import com.momken.health.ui.SettingsScreen
import com.momken.health.ui.PermissionCenterScreen
import com.momken.health.ui.ActivityScreen
import com.momken.health.ui.HealthModalSheet
import com.momken.health.ui.createMedicalRecordPdf
import com.momken.health.ui.renderMedicalRecordPdfPreview
import com.momken.health.ui.shareMedicalRecordPdf
import com.momken.health.ui.printMedicalRecordPdf
import com.momken.health.ui.HealthChoiceField
import com.momken.health.ui.HealthSectionTitle
import com.momken.health.ui.HealthTextField
import com.momken.health.ui.HealthTokens
import com.momken.health.ui.TimelineMeasurement
import com.momken.health.ui.trustedTimelineMeasurements
import com.momken.health.ui.filterMedicalRecords
import com.momken.health.ui.sortMedicalRecords
import com.momken.health.ui.groupMedicalRecordsByMonth
import com.momken.health.ui.medicalRecordMonthLabel
import com.momken.health.ui.medicalRecordArchivePresentation
import com.momken.health.ui.isValidOptionalIsoDate
import com.momken.health.ui.shouldShowWhatsNew
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sessions = AndroidSessionStore(applicationContext)
        val localVault = AndroidLocalHealthVault(applicationContext)
        LocalHealthVaultRegistry.current = localVault
        LocalAttachmentVaultRegistry.current = LocalAttachmentVault(applicationContext, localVault)
        val factory = AuthViewModelFactory(AuthRepository(sessions), sessions, localVault)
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
internal fun MomkenHealthTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    val scheme = if (dark) com.momken.health.ui.momkenHealthDarkColorScheme()
        else com.momken.health.ui.momkenHealthLightColorScheme()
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
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher),
            contentDescription = "My Health",
            modifier = Modifier.size(112.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthApp(vm: AuthViewModel, darkTheme: Boolean, onThemeChange: (Boolean) -> Unit) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val preferences = remember { context.getSharedPreferences("momken-health-ui", android.content.Context.MODE_PRIVATE) }
    var language by remember { mutableStateOf(preferences.getString("language", "ar") ?: "ar") }
    val navigation = remember { HealthNavigationBackStack() }
    var page by remember { mutableStateOf(navigation.current) }
    var confirmExit by remember { mutableStateOf(false) }
    var resultDialog by remember { mutableStateOf<Pair<Boolean,String>?>(null) }
    LaunchedEffect(state.message) { state.message?.takeIf { it.isNotBlank() }?.let { resultDialog = true to localizeMessage(it, language) } }
    LaunchedEffect(state.error) { state.error?.takeIf { it.isNotBlank() }?.let { resultDialog = false to localizeError(it, language) } }
    var showAppSwitcher by remember { mutableStateOf(false) }
    var showFeatureInfo by remember { mutableStateOf(false) }
    fun navigate(destination: HealthPage) {
        navigation.navigate(destination)
        page = navigation.current
    }
    fun goBack() {
        if (navigation.back()) page = navigation.current else confirmExit = true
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
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        LocalHealthOperationFeedback provides { success, message ->
            val feedback = healthOperationFeedback(success, message, language)
            resultDialog = feedback.success to feedback.message
        }
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                if (state.step != AuthStep.SIGNED_IN) {
                    AuthScreen(state, vm, language, ::switchLanguage)
                } else {
                    Column(Modifier.fillMaxSize()) {
                        if (shouldShowSecondaryAppBar(page)) {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { goBack() }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = tr("رجوع", "Back", language))
                                }
                                Text(
                                    secondaryPageTitle(page, language, selectedFeatureId),
                                    Modifier.weight(1f).padding(start = 8.dp),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (page == HealthPage.FEATURE) {
                                    IconButton(onClick = { showFeatureInfo = true }) {
                                        Icon(Icons.Default.Info, contentDescription = tr("معلومات الخدمة", "Service information", language), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            when (page) {
                                HealthPage.HOME -> DashboardScreen(
                                    state, language,
                                    onProfile = { navigate(HealthPage.PROFILE) },
                                    onRecords = { navigate(HealthPage.RECORDS) }
                                )
                                HealthPage.RECORDS -> RecordsScreen(state, language, {}, vm::addMedicalRecord, vm::updateMedicalRecord, vm::deleteMedicalRecord, vm::importHealthAttachment, vm::deleteHealthAttachment)
                                HealthPage.SERVICES -> HealthFeatureHub(language) { featureId -> selectedFeatureId = featureId; navigate(HealthPage.FEATURE) }
                                HealthPage.FEATURE -> HealthFeatureDetail(selectedFeatureId, language, state.session?.accessToken.orEmpty(), state.roles, onInfo = { showFeatureInfo = true })
                                HealthPage.SETTINGS -> SettingsScreen(language, darkTheme = darkTheme, accountLinked = state.session != null, onThemeChange = onThemeChange, onLanguageChange = ::switchLanguage, onPermissions = { navigate(HealthPage.PERMISSIONS) }, onLinkAccount = { vm.startAccountLink() }, onSignOut = { vm.signOut() }, onLocalDataRestored = { vm.refreshLocalDataAfterRestore() })
                                HealthPage.PERMISSIONS -> PermissionCenterScreen(language)
                                HealthPage.ACTIVITY -> ActivityScreen(language, state.session?.accessToken.orEmpty())
                                HealthPage.DRUGS -> DrugCatalogScreen(language, state.session?.accessToken.orEmpty())
                                HealthPage.PLANNER -> PlannerScreen(language, state.session?.accessToken.orEmpty()) { featureId -> selectedFeatureId = featureId; navigate(HealthPage.FEATURE) }
                                HealthPage.PROFILE -> ProfileScreen(
                                    state, language,
                                    onLanguageChange = {},
                                    onProfileChange = { updated -> vm.updateProfile { updated } },
                                    onSave = vm::saveProfile
                                )
                            }
                        }
                        if (shouldShowBottomNavigation(page)) {
                            HealthBottomNavigation(
                                currentPage = page,
                                language = language,
                                onNavigate = { destination -> navigation.selectPrimary(destination); page = navigation.current },
                                onOpenSwitcher = { showAppSwitcher = true }
                            )
                        }
                    }
                }

                if (showAppSwitcher && state.step == AuthStep.SIGNED_IN) {
                    HealthModalSheet(tr("كل التطبيقات والأقسام", "All apps and sections", language), onDismiss = { showAppSwitcher = false }) {
                        HealthAppSwitcherContent(
                            language = language,
                            onSelect = { destination ->
                                showAppSwitcher = false
                                navigate(destination)
                            }
                        )
                    }
                }

                if (showFeatureInfo && page == HealthPage.FEATURE) {
                    com.momken.health.features.HealthServiceInfoSheet(
                        featureId = selectedFeatureId,
                        language = language,
                        onDismiss = { showFeatureInfo = false }
                    )
                }

                if (confirmExit) AlertDialog(
                    onDismissRequest = { confirmExit = false },
                    title = { Text(tr("تأكيد الخروج", "Confirm exit", language)) },
                    text = { Text(tr("هل أنت متأكد من إغلاق التطبيق؟", "Are you sure you want to close the app?", language)) },
                    confirmButton = { TextButton(onClick = { confirmExit = false; (context as? Activity)?.finish() }) { Text(tr("إغلاق التطبيق", "Close app", language)) } },
                    dismissButton = { TextButton(onClick = { confirmExit = false }) { Text(tr("إلغاء", "Cancel", language)) } }
                )

                resultDialog?.let { (success, message) ->
                    AlertDialog(onDismissRequest = { resultDialog = null }, icon = { Icon(if(success) Icons.Default.CheckCircle else Icons.Default.WarningAmber, null, tint = if(success) Color(0xFF16A34A) else MaterialTheme.colorScheme.error, modifier = Modifier.size(42.dp)) }, title = { Text(if(success) tr("تمت العملية بنجاح", "Completed successfully", language) else tr("تعذر إكمال العملية", "Unable to complete", language)) }, text = { Text(message) }, confirmButton = { TextButton(onClick = { resultDialog = null }) { Text(tr("حسنًا", "OK", language)) } })
                }
                if (showWhatsNew && state.step == AuthStep.SIGNED_IN) {
                    HealthModalSheet(tr("ما الجديد", "What’s new", language), onDismiss = ::dismissWhatsNew) {
                        WhatsNewSheet(language, onContinue = ::dismissWhatsNew)
                    }
                }
            }
        }
    }
}

internal fun secondaryPageTitle(page: HealthPage, language: String, featureId: String = "appointments"): String = when (page) {
    HealthPage.PROFILE -> tr("الملف الصحي", "Health profile", language)
    HealthPage.FEATURE -> healthFeatureTitle(featureId, language)
    HealthPage.SETTINGS -> tr("الإعدادات", "Settings", language)
    HealthPage.PERMISSIONS -> tr("مركز الصلاحيات", "Permission center", language)
    HealthPage.ACTIVITY -> tr("النشاط والحركة", "Activity", language)
    HealthPage.DRUGS -> tr("البحث عن الأدوية", "Medicine search", language)
    HealthPage.PLANNER -> tr("التخطيط الصحي", "Health planner", language)
    HealthPage.HOME -> tr("الرئيسية", "Home", language)
    HealthPage.RECORDS -> tr("السجل الصحي", "Health records", language)
    HealthPage.SERVICES -> tr("الخدمات", "Services", language)
}

@Composable
internal fun HealthBottomNavigation(currentPage: HealthPage, language: String, onNavigate: (HealthPage) -> Unit, onOpenSwitcher: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 10.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(72.dp).padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            primaryHealthNavigation.forEach { item ->
                val selected = currentPage == item.page || (item.page == HealthPage.SERVICES && currentPage == HealthPage.FEATURE)
                val scale by animateFloatAsState(if (selected) 1.06f else 1f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f), label = "nav-icon-scale")
                val title = if (language == "ar") item.titleAr else item.titleEn
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp))
                        .background(Color.Transparent)
                        .clickable { onNavigate(item.page) }
                        .semantics { contentDescription = title },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        when (item.page) { HealthPage.HOME -> Icons.Default.Home; HealthPage.RECORDS -> Icons.Default.FolderOpen; else -> Icons.Default.HealthAndSafety },
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(23.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpenSwitcher)
                    .semantics { contentDescription = if (language == "ar") "التطبيقات" else "App switcher" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                Spacer(Modifier.height(3.dp))
                Text(if (language == "ar") "التطبيقات" else "Apps", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Medium, maxLines = 1)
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
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(HealthTokens.RadiusLarge), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            Column(Modifier.padding(22.dp)) {
                when (state.step) {
                    AuthStep.LOCAL_SETUP -> {
                        Text(tr("أنشئ ملفك الصحي", "Create your health profile", language), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text(tr("ابدأ دون حساب أو اتصال بالإنترنت. بياناتك تُحفظ على هذا الجهاز فقط، ويمكنك ربط حساب ومزامنة البيانات لاحقًا بموافقتك.", "Start without an account or internet connection. Your data stays on this device. You can link an account and choose cloud sync later.", language), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 21.sp)
                        Spacer(Modifier.height(20.dp))
                        HealthTextField(tr("الاسم الكامل", "Full name", language), state.profile.fullName, { value -> vm.updateProfile { profile -> profile.copy(fullName = value) } })
                        HealthTextField(tr("تاريخ الميلاد (اختياري)", "Date of birth (optional)", language), state.profile.dateOfBirth, { value -> vm.updateProfile { profile -> profile.copy(dateOfBirth = value) } }, placeholder = "YYYY-MM-DD")
                        HealthTextField(tr("فصيلة الدم (اختياري)", "Blood type (optional)", language), state.profile.bloodType, { value -> vm.updateProfile { profile -> profile.copy(bloodType = value) } }, placeholder = "A+, O-, …")
                        PrimaryAction(tr("إنشاء ملفي الصحي", "Create my health profile", language), state.loading, vm::completeLocalSetup, enabled = state.profile.fullName.isNotBlank())
                        Spacer(Modifier.height(8.dp))
                        Text(tr("يمكنك إضافة الحساسية والأمراض والأدوية والوثائق والقياسات لاحقًا من الملف الصحي.", "You can add allergies, conditions, medications, documents and measurements later.", language), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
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
private fun DashboardScreen(state: AuthUiState, language: String, onProfile: () -> Unit, onRecords: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Box(Modifier.fillMaxWidth().height(62.dp), contentAlignment = Alignment.Center) {
            Text("MOMKEN HEALTH", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Surface(
                Modifier.align(Alignment.CenterStart).size(48.dp)
                    .semantics { contentDescription = tr("فتح الملف الشخصي", "Open profile", language) }
                    .clickable(onClick = onProfile),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .5f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Person, contentDescription = tr("الملف الشخصي", "Profile", language), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Surface(
                Modifier.align(Alignment.CenterEnd).size(48.dp)
                    .semantics { contentDescription = tr("فتح السجلات الطبية", "Open medical records", language) }
                    .clickable(onClick = onRecords),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .5f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.FolderOpen, contentDescription = tr("السجلات الطبية", "Medical records", language), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(tr("مساحتك الصحية", "Your health space", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(state.profile.fullName.ifBlank { tr("مرحبًا بك", "Welcome", language) }, color = MaterialTheme.colorScheme.onSurface, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(tr("كل ما يهم صحتك، بوضوح وخصوصية.", "A clearer, more private view of your health.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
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
                MetricCard(tr("نبض القلب", "Heart rate", language), heart?.let { "%.0f".format(java.util.Locale.US, it.value) } ?: "—", heart?.unit ?: "bpm", "♥", MaterialTheme.colorScheme.errorContainer, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "heart_rate_bpm" }.takeLast(12).map { it.value })
                MetricCard(tr("تشبع الأكسجين", "Oxygen saturation", language), oxygen?.let { "%.0f".format(java.util.Locale.US, it.value) } ?: "—", oxygen?.unit ?: "%", "O₂", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "oxygen_saturation_pct" }.takeLast(12).map { it.value })
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                val pressure = if (sys != null && dia != null) sys.value.toInt().toString() + "/" + dia.value.toInt().toString() else "—"
                MetricCard(tr("ضغط الدم", "Blood pressure", language), pressure, "mmHg", "↕", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "blood_pressure_systolic" }.takeLast(12).map { it.value })
                MetricCard(tr("سكر الدم", "Blood glucose", language), glucose?.let { "%.1f".format(java.util.Locale.US, it.value) } ?: "—", glucose?.unit ?: "mmol/L", "◌", MaterialTheme.colorScheme.surfaceVariant, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "blood_glucose_mmol" }.takeLast(12).map { it.value })
            }
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                MetricCard(tr("الطول", "Height", language), state.dashboard.heightCm?.let { "%.0f".format(java.util.Locale.US, it) } ?: "—", tr("سم", "cm", language), "↕", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "height_cm" }.takeLast(12).map { it.value })
                MetricCard(tr("الوزن", "Weight", language), state.dashboard.weightKg?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", tr("كجم", "kg", language), "⚖", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f), state.dashboard.measurementHistory.filter { it.metric == "weight_kg" }.takeLast(12).map { it.value })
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
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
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
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(25.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("ملخص الصحة", "Health summary", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(tr("نظرة على أحدث بياناتك المسجلة", "A view of your latest recorded health data", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                }
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = CircleShape) {
                    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(23.dp))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("مؤشر كتلة الجسم", "Body mass index", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(state.dashboard.bmi?.let { "%.1f".format(java.util.Locale.US, it) } ?: "—", color = MaterialTheme.colorScheme.onSurface, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text("kg/m²", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(tr("السجلات الطبية", "Medical records", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    Text(state.dashboard.medicalRecordCount.toString(), color = MaterialTheme.colorScheme.primary, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(13.dp))
            Text(tr("تُعرض القياسات كما سُجلت، دون تقدير أو تشخيص تلقائي.", "Measurements are shown as recorded, without automated estimates or diagnosis.", language), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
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
private fun MetricCard(title: String, value: String, unit: String, glyph: String, tint: Color, modifier: Modifier = Modifier, history: List<Double> = emptyList()) {
    AppleHealthMetricCard(
        title = title,
        value = value,
        unit = unit,
        history = history,
        accent = if (glyph == "♥") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = modifier,
        context = tr("لا يوجد سجل اتجاه بعد", "No trend history yet", if (LocalLayoutDirection.current == LayoutDirection.Rtl) "ar" else "en")
    )
}

@Composable
private fun SummaryCard(glyph: String, title: String, value: String, tint: Color, background: Color) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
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
private fun RecordsScreen(state: AuthUiState, language: String, onLanguageChange: () -> Unit, onAddRecord: (String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> }, onUpdateRecord: (MedicalRecord) -> Unit = {}, onDeleteRecord: (String) -> Unit = {}, onAddAttachment: (android.net.Uri, String?) -> Unit = { _, _ -> }, onDeleteAttachment: (String) -> Unit = {}) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("all") }
    var selectedRecord by remember { mutableStateOf<MedicalRecord?>(null) }
    var showDemoPreview by remember { mutableStateOf(false) }
    var showRecordEditor by remember { mutableStateOf(false) }
    var editingRecord by remember { mutableStateOf<MedicalRecord?>(null) }
    var pendingAttachmentRecordId by remember { mutableStateOf<String?>(null) }
    val attachmentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAddAttachment(uri, pendingAttachmentRecordId)
        pendingAttachmentRecordId = null
    }
    val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val archivePresentation = remember(state.records, showDemoPreview) {
        medicalRecordArchivePresentation(state.records, demoMedicalRecords(), showDemoPreview)
    }
    val displayRecords = archivePresentation.records
    val visibleRecords = remember(displayRecords, query, selectedType) {
        sortMedicalRecords(filterMedicalRecords(displayRecords, query, selectedType))
    }
    val recordGroups = remember(visibleRecords) { groupMedicalRecordsByMonth(visibleRecords) }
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
        Spacer(Modifier.height(12.dp))
        Button(onClick = { editingRecord = null; showRecordEditor = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("إضافة سجل طبي", "Add medical record", language)) }
        OutlinedButton(onClick = { pendingAttachmentRecordId = null; attachmentPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text(tr("استيراد مستند إلى الجهاز", "Import document to this device", language)) }
        Spacer(Modifier.height(12.dp))
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, shadowElevation = 1.dp
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp).size(26.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (archivePresentation.isDemoPreview) tr("معاينة تجريبية", "Demo preview", language)
                        else tr("ملفك الطبي", "Your medical archive", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(displayRecords.size.toString(), color = MaterialTheme.colorScheme.onSurface, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (archivePresentation.isDemoPreview) tr("نماذج توضيحية — غير مرتبطة بحسابك", "Sample records — not linked to your account", language)
                        else tr("سجلات محفوظة على هذا الجهاز", "records saved on this device", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                if (state.healthDataLoading) CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.primary, strokeWidth = 2.dp)
            }
        }
        if (state.records.isEmpty() && !state.healthDataLoading) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { showDemoPreview = !showDemoPreview }) {
                Text(
                    if (showDemoPreview) tr("إخفاء البيانات التجريبية", "Hide demo records", language)
                    else tr("معاينة بيانات تجريبية", "Preview demo records", language)
                )
            }
            if (archivePresentation.isDemoPreview) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
                    Text(
                        tr("بيانات تجريبية للمعاينة فقط — ليست سجلات طبية حقيقية", "Demo data for preview only — not real medical records", language),
                        Modifier.padding(11.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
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
                    modifier = Modifier.heightIn(min = 48.dp),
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
        if (displayRecords.isEmpty() && !state.healthDataLoading) {
            EmptyRecordsCard(language, noSearchResults = false)
        } else if (visibleRecords.isEmpty() && !state.healthDataLoading) {
            EmptyRecordsCard(language, noSearchResults = true)
        }
        recordGroups.forEach { group ->
            Text(
                medicalRecordMonthLabel(group.key, language),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 7.dp)
            )
            group.records.forEach { record ->
                MedicalRecordCard(record, language) { selectedRecord = record }
                Spacer(Modifier.height(10.dp))
            }
        }
        if (state.attachments.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            HealthSectionTitle(tr("المستندات المحفوظة محليًا", "Documents stored locally", language))
            state.attachments.forEach { attachment ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(attachment.fileName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text("${(attachment.sizeBytes + 1023) / 1024} KB · ${if (attachment.linkedRecordId == null) tr("ملف عام", "General file", language) else tr("مرتبط بسجل طبي", "Linked to a medical record", language)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { onDeleteAttachment(attachment.id) }) { Text(tr("حذف", "Delete", language), color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        state.error?.let { Text(localizeError(it, language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp) }
        Spacer(Modifier.height(12.dp))
    }
    selectedRecord?.let { record ->
        HealthModalSheet(record.title, onDismiss = { selectedRecord = null }, showHeader = false) {
            MedicalRecordDetailsSheet(record, language, onClose = { selectedRecord = null }, onEdit = { editingRecord = record; selectedRecord = null; showRecordEditor = true }, onDelete = { onDeleteRecord(record.id); selectedRecord = null }, onAttach = { pendingAttachmentRecordId = record.id; attachmentPicker.launch(arrayOf("*/*")) })
        }
    }
    if (showRecordEditor) {
        MedicalRecordEditorDialog(editingRecord, language, onDismiss = { showRecordEditor = false }) { edited ->
            if (edited.id.isBlank()) onAddRecord(edited.title, edited.recordType, edited.facility, edited.clinician, edited.date, edited.summary)
            else onUpdateRecord(edited)
            showRecordEditor = false
        }
    }
}

@Composable
private fun MedicalRecordEditorDialog(record: MedicalRecord?, language: String, onDismiss: () -> Unit, onSave: (MedicalRecord) -> Unit) {
    var title by remember(record?.id) { mutableStateOf(record?.title.orEmpty()) }
    var type by remember(record?.id) { mutableStateOf(record?.recordType ?: "visit") }
    var facility by remember(record?.id) { mutableStateOf(record?.facility.orEmpty()) }
    var clinician by remember(record?.id) { mutableStateOf(record?.clinician.orEmpty()) }
    var date by remember(record?.id) { mutableStateOf(record?.date ?: java.time.LocalDate.now().toString()) }
    var summary by remember(record?.id) { mutableStateOf(record?.summary.orEmpty()) }
    val types = listOf("visit", "lab", "imaging", "prescription", "vaccination", "discharge", "other")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (record == null) tr("إضافة سجل طبي", "Add medical record", language) else tr("تعديل السجل الطبي", "Edit medical record", language)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(tr("عنوان السجل *", "Record title *", language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text(tr("نوع السجل", "Record type", language), fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    types.forEach { option -> FilterChip(selected = type == option, onClick = { type = option }, label = { Text(recordTypeLabel(option, language)) }) }
                }
                OutlinedTextField(facility, { facility = it }, label = { Text(tr("الجهة الطبية", "Facility", language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(clinician, { clinician = it }, label = { Text(tr("المختص", "Clinician", language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text(tr("التاريخ", "Date", language)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("YYYY-MM-DD") })
                OutlinedTextField(summary, { summary = it }, label = { Text(tr("التفاصيل والملاحظات", "Details and notes", language)) }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = {
                val base = record ?: MedicalRecord("", "", "visit", "", "", java.time.LocalDate.now().toString(), "")
                onSave(base.copy(title = title, recordType = type, facility = facility, clinician = clinician, date = date, summary = summary))
            }) { Text(tr("حفظ محليًا", "Save locally", language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("إلغاء", "Cancel", language)) } }
    )
}

private fun demoMedicalRecords(): List<MedicalRecord> = listOf(
    MedicalRecord("demo-visit-1", "استشارة طب الأسرة / Family medicine visit", "visit", "مركز صنعاء الطبي / Sana'a Medical Center", "د. سارة العريقي / Dr. Sara Al-Ariqi", "2026-11-28", "زيارة متابعة تجريبية. الشكوى الرئيسية: مراجعة عامة. الخطة: متابعة دورية حسب الحاجة. هذه بيانات توضيحية فقط."),
    MedicalRecord("demo-lab-1", "تحليل صورة الدم الكاملة / CBC", "lab", "مختبرات الشفاء / Al-Shifa Laboratories", "أ. خالد الهمداني / Khaled Al-Hamdani", "2026-11-20", "نتيجة توضيحية: WBC 6.2 ×10⁹/L، Hb 13.8 g/dL، Platelets 250 ×10⁹/L. القيم غير حقيقية ولا تستخدم لاتخاذ قرار علاجي."),
    MedicalRecord("demo-image-1", "تصوير أشعة سينية / Chest X-ray", "imaging", "مستشفى الثورة التعليمي / Al-Thawra Teaching Hospital", "د. أمين صالح / Dr. Amin Saleh", "2026-10-16", "تقرير تصوير تجريبي: تمت إضافة وصف توضيحي للصورة ومراجعة التقرير. لا يمثل فحصاً فعلياً."),
    MedicalRecord("demo-rx-1", "وصفة طبية تجريبية / Sample prescription", "prescription", "مستشفى جامعة العلوم / University of Science Hospital", "د. ليلى القباطي / Dr. Laila Al-Qubati", "2026-09-12", "عنصر وصفة للعرض فقط. لا يحتوي على تعليمات جرعات حقيقية ولا ينبغي استخدامه كإرشاد دوائي."),
    MedicalRecord("demo-vax-1", "سجل تطعيم / Vaccination record", "vaccination", "مركز الرعاية المجتمعية / Community Care Center", "د. محمد المتوكل / Dr. Mohammed Al-Mutawakel", "2026-08-03", "بيان تطعيم تجريبي مع تاريخ واسم جهة افتراضية لأغراض معاينة واجهة السجل."),
    MedicalRecord("demo-discharge-1", "ملخص خروج / Discharge summary", "discharge", "مستشفى الأمل التخصصي / Al-Amal Specialist Hospital", "د. ناصر الحكيمي / Dr. Nasser Al-Hakimi", "2026-07-21", "ملخص خروج تجريبي يتضمن سبب الدخول، ملخص الرعاية، وتعليمات المتابعة الوهمية. ليس مستنداً طبياً.")
)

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
private fun MedicalRecordDetailsSheet(record: MedicalRecord, language: String, onClose: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onAttach: () -> Unit) {
    var showAttachment by remember(record.id) { mutableStateOf(false) }
    var pdfFile by remember(record.id) { mutableStateOf<File?>(null) }
    var pdfPreview by remember(record.id) { mutableStateOf<Bitmap?>(null) }
    var pdfLoading by remember(record.id) { mutableStateOf(false) }
    var pdfError by remember(record.id) { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun ensurePdf(onReady: (File) -> Unit = {}) {
        val existing = pdfFile
        if (existing != null && existing.exists()) {
            onReady(existing)
            return
        }
        if (pdfLoading) return
        pdfLoading = true
        pdfError = false
        scope.launch {
            try {
                val generated = withContext(Dispatchers.IO) {
                    createMedicalRecordPdf(context.applicationContext, record, language)
                }
                val rendered = withContext(Dispatchers.IO) { renderMedicalRecordPdfPreview(generated) }
                pdfFile = generated
                pdfPreview = rendered
                onReady(generated)
            } catch (_: Exception) {
                pdfError = true
            } finally {
                pdfLoading = false
            }
        }
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
        Text(recordTypeLabel(record.recordType, language), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(5.dp))
        Text(record.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        RecordDetailRow(tr("تاريخ الموعد / التسجيل", "Appointment / record date", language), record.date)
        RecordDetailRow(tr("تاريخ التقرير / النتيجة", "Report / result date", language), record.date)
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
        Spacer(Modifier.height(14.dp))
        Surface(
            Modifier.fillMaxWidth().clickable {
                showAttachment = true
                ensurePdf()
            },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("التقرير المرفق (PDF)", "Attached report (PDF)", language), color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (pdfLoading) tr("جارٍ إنشاء ملف PDF...", "Generating PDF...", language)
                        else pdfFile?.name ?: tr("ملف PDF توضيحي قابل للمعاينة والمشاركة", "Illustrative PDF ready to preview and share", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                if (pdfLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Default.ArrowOutward, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (pdfError) {
            Text(tr("تعذر إنشاء ملف PDF. حاول مرة أخرى.", "Could not generate the PDF. Please try again.", language), color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { ensurePdf { shareMedicalRecordPdf(context, it, record.title) } },
                enabled = !pdfLoading,
                modifier = Modifier.weight(1f)
            ) { Text(tr("مشاركة PDF", "Share PDF", language)) }
            OutlinedButton(
                onClick = { ensurePdf { printMedicalRecordPdf(context, it, record.title) } },
                enabled = !pdfLoading,
                modifier = Modifier.weight(1f)
            ) { Text(tr("طباعة PDF", "Print PDF", language)) }
        }
        Spacer(Modifier.height(12.dp))
        if (!record.id.startsWith("demo-")) {
            OutlinedButton(onClick = onAttach, modifier = Modifier.fillMaxWidth()) { Text(tr("إرفاق مستند من الجهاز", "Attach a document from this device", language)) }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text(tr("تعديل", "Edit", language)) }
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(tr("حذف", "Delete", language)) }
            }
            Spacer(Modifier.height(8.dp))
        }
        PrimaryAction(tr("إغلاق", "Close", language), false, onClose)
    }

    if (showAttachment) {
        HealthModalSheet(tr("معاينة ملف PDF", "PDF preview", language), onDismiss = { showAttachment = false }) {
            when {
                pdfLoading -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                pdfPreview != null -> {
                    Surface(
                        Modifier.fillMaxWidth(),
                        color = Color.White,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Image(
                            bitmap = pdfPreview!!.asImageBitmap(),
                            contentDescription = tr("معاينة الصفحة الأولى من ملف PDF", "PDF first page preview", language),
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.FillWidth
                        )
                    }
                    Text(
                        tr("معاينة الصفحة الأولى. الملف PDF كامل ويمكن مشاركته أو طباعته.", "First-page preview. The full PDF can be shared or printed.", language),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { pdfFile?.let { shareMedicalRecordPdf(context, it, record.title) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("مشاركة", "Share", language)) }
                        Button(
                            onClick = { pdfFile?.let { printMedicalRecordPdf(context, it, record.title) } },
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("طباعة", "Print", language)) }
                    }
                }
                pdfError -> Text(
                    tr("تعذر إنشاء ملف PDF. أغلق المعاينة وحاول مجدداً.", "Could not create the PDF. Close the preview and try again.", language),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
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
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp, shadowElevation = 1.dp) {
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
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun ProfileSection(icon: String, title: String, description: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(23.dp), color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp, shadowElevation = 1.dp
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
                onProfile = {},
                onRecords = {}
            )
        }
    }
}

@Preview(name = "App switcher · Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppSwitcherArabicPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                HealthModalSheet("كل التطبيقات والأقسام", onDismiss = {}) {
                    HealthAppSwitcherContent(language = "ar", onSelect = {})
                }
            }
        }
    }
}

@Preview(name = "App switcher · English", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppSwitcherEnglishPreview() {
    MomkenHealthTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                HealthModalSheet("All apps and sections", onDismiss = {}) {
                    HealthAppSwitcherContent(language = "en", onSelect = {})
                }
            }
        }
    }
}

@Preview(name = "App switcher · Dark Arabic", showBackground = true, widthDp = 393, heightDp = 852)
@Composable
private fun AppSwitcherDarkArabicPreview() {
    MomkenHealthTheme(dark = true) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                HealthModalSheet("كل التطبيقات والأقسام", onDismiss = {}) {
                    HealthAppSwitcherContent(language = "ar", onSelect = {})
                }
            }
        }
    }
}
