package com.momken.health.features

data class HealthFeature(val id: String, val titleAr: String, val titleEn: String, val descriptionAr: String, val descriptionEn: String, val glyph: String, val group: String)

val healthFeatureCatalog = listOf(
    HealthFeature("appointments", "المواعيد الطبية", "Appointments", "إدارة زياراتك ومواعيد المتابعة", "Manage visits and follow-up appointments", "▦", "medical"),
    HealthFeature("medications", "الأدوية والوصفات", "Medications", "قائمة الأدوية وتعليمات الاستخدام", "Medication list and instructions", "＋", "medical"),
    HealthFeature("vaccinations", "التطعيمات", "Vaccinations", "سجل التطعيمات والجرعات", "Vaccination and dose history", "✚", "medical"),
    HealthFeature("labs", "التحاليل المخبرية", "Lab results", "نتائج المختبر وتقارير الفحوصات", "Laboratory and test results", "⚗", "medical"),
    HealthFeature("imaging", "الأشعة والتصوير", "Imaging", "تقارير وصور الأشعة", "Imaging reports and studies", "▧", "medical"),
    HealthFeature("procedures", "الإجراءات الطبية", "Procedures", "العمليات والإجراءات المسجلة", "Recorded procedures and surgeries", "⌁", "medical"),
    HealthFeature("activity", "النشاط والحركة", "Activity", "متابعة الحركة والتمارين والأهداف", "Track movement, exercise and goals", "↗", "wellness"),
    HealthFeature("sleep", "النوم", "Sleep", "عرض سجل النوم ومدته", "Review sleep history and duration", "☾", "wellness"),
    HealthFeature("nutrition", "التغذية والماء", "Nutrition & water", "متابعة الوجبات والترطيب", "Track meals and hydration", "◉", "wellness"),
    HealthFeature("reminders", "التذكيرات", "Reminders", "تنظيم تنبيهات المتابعة والعناية", "Organize care and follow-up reminders", "◷", "tools"),
    HealthFeature("care-plan", "خطة الرعاية", "Care plan", "الأهداف والخطوات المتفق عليها", "Goals and agreed care steps", "☷", "medical"),
    HealthFeature("consents", "الموافقات والخصوصية", "Consents & privacy", "إدارة مشاركة بياناتك وصلاحياتها", "Manage data sharing and permissions", "盾", "tools"),
    HealthFeature("vitals", "القياسات الحيوية", "Vital signs", "مراجعة القياسات ومصادرها وتواريخها", "Review measurements, sources and timestamps", "♥", "medical"),
    HealthFeature("allergies", "الحساسية", "Allergies", "مراجعة معلومات الحساسية المسجلة", "Review recorded allergy information", "!", "medical"),
    HealthFeature("conditions", "الحالات الصحية", "Health conditions", "عرض الحالات التي أضفتها أو وثقها مقدم الرعاية", "View conditions you added or a provider documented", "+", "medical"),
    HealthFeature("documents", "الوثائق الصحية", "Health documents", "تنظيم الملفات والتقارير الصحية", "Organize health files and reports", "▤", "medical"),
    HealthFeature("providers", "مقدمو الرعاية", "Care providers", "إدارة الجهات والأطباء المرتبطين برعايتك", "Manage care organizations and clinicians", "✚", "medical"),
    HealthFeature("devices", "الأجهزة المتصلة", "Connected devices", "إدارة مصادر بيانات النشاط والقياسات", "Manage activity and measurement sources", "⌁", "wellness"),
    HealthFeature("family", "مشاركة الأسرة", "Family sharing", "إدارة مشاركة المعلومات بموافقة واضحة", "Manage information sharing with explicit consent", "♧", "tools"),
    HealthFeature("insurance", "التأمين الصحي", "Health coverage", "حفظ معلومات التغطية والوثائق", "Keep coverage details and documents", "▣", "tools"),
    HealthFeature("emergency", "بطاقة الطوارئ", "Emergency card", "عرض معلومات الطوارئ التي اخترت حفظها", "View emergency details you chose to save", "!", "tools"),
    HealthFeature("health-connect", "مصدر البيانات الصحية", "Health Connect", "قراءة الخطوات والنوم من المصادر التي تسمح بها", "Read steps and sleep from sources you authorize", "⇄", "wellness"),
    HealthFeature("health-goals", "الأهداف الصحية", "Health goals", "تنظيم أهداف العافية ومتابعة التقدم", "Organize wellness goals and track progress", "◎", "wellness")
)

fun featureById(id: String): HealthFeature? = healthFeatureCatalog.firstOrNull { it.id == id }

fun healthFeatureTitle(featureId: String, language: String): String {
    val feature = featureById(featureId) ?: return if (language == "ar") "تفاصيل الخدمة" else "Service details"
    return if (language == "ar") feature.titleAr else feature.titleEn
}

fun demoEntriesFor(featureId: String, language: String): List<Pair<String, String>> {
    val ar = language == "ar"
    val entries = when (featureId) {
        "appointments" -> listOf((if (ar) "موعد متابعة" else "Follow-up visit") to (if (ar) "مثال توضيحي · لم يتم الحجز" else "Demo only · not booked"), (if (ar) "زيارة طبيب الأسرة" else "Family doctor visit") to (if (ar) "مثال توضيحي · لا يوجد مقدم خدمة" else "Demo only · no provider assigned"))
        "medications" -> listOf((if (ar) "قائمة الأدوية" else "Medication list") to (if (ar) "لا توجد أدوية مرتبطة بحسابك" else "No medications linked to your account"))
        "vaccinations" -> listOf((if (ar) "سجل التطعيمات" else "Vaccination record") to (if (ar) "لا توجد جرعات مسجلة" else "No doses recorded"))
        "labs" -> listOf((if (ar) "نتائج المختبر" else "Lab results") to (if (ar) "اربط تقريراً طبياً لعرض النتائج" else "Add a medical report to view results"))
        "imaging" -> listOf((if (ar) "تقارير التصوير" else "Imaging reports") to (if (ar) "لا توجد تقارير مرفقة" else "No reports attached"))
        "procedures" -> listOf((if (ar) "السجل الإجرائي" else "Procedure history") to (if (ar) "لا توجد إجراءات مسجلة" else "No procedures recorded"))
        "activity" -> listOf((if (ar) "الخطوات" else "Steps") to (if (ar) "لا يوجد مصدر نشاط متصل" else "No activity source connected"), (if (ar) "التمارين" else "Workouts") to (if (ar) "اربط مصدراً متوافقاً لعرض النشاط" else "Connect a supported source to view activity"))
        "sleep" -> listOf((if (ar) "سجل النوم" else "Sleep history") to (if (ar) "لا توجد قياسات نوم متاحة" else "No sleep measurements available"))
        "nutrition" -> listOf((if (ar) "سجل التغذية" else "Nutrition log") to (if (ar) "ابدأ بإضافة وجباتك ومقدار الماء" else "Start by logging meals and water"))
        "reminders" -> listOf((if (ar) "التذكيرات" else "Reminders") to (if (ar) "لا توجد تذكيرات مفعلة" else "No active reminders"))
        "care-plan" -> listOf((if (ar) "خطة الرعاية" else "Care plan") to (if (ar) "لا توجد خطة رعاية مضافة" else "No care plan added"))
        "consents" -> listOf((if (ar) "مشاركة البيانات" else "Data sharing") to (if (ar) "لا توجد موافقات مشاركة نشطة" else "No active sharing consents"), (if (ar) "صلاحيات التطبيق" else "App permissions") to (if (ar) "يمكنك مراجعة أذونات الجهاز من إعدادات Android" else "Review device permissions in Android settings"))
        "vitals" -> listOf((if (ar) "مصادر القياسات" else "Measurement sources") to (if (ar) "ستظهر القياسات الموثقة مع المصدر والوحدة والتاريخ" else "Verified measurements appear with source, unit and date"))
        "allergies" -> listOf((if (ar) "معلومات الحساسية" else "Allergy information") to (if (ar) "لا توجد معلومات حساسية موثقة هنا" else "No verified allergy information is available here"))
        "conditions" -> listOf((if (ar) "الحالات المسجلة" else "Recorded conditions") to (if (ar) "لا توجد حالات صحية مضافة" else "No health conditions added"))
        "documents" -> listOf((if (ar) "ملفاتك الصحية" else "Your health files") to (if (ar) "لم تتم إضافة وثائق بعد" else "No documents added yet"))
        "providers" -> listOf((if (ar) "مقدمو الرعاية" else "Care providers") to (if (ar) "لا توجد جهات رعاية مرتبطة" else "No care providers linked"))
        "devices" -> listOf((if (ar) "مصادر الأجهزة" else "Device sources") to (if (ar) "لا توجد أجهزة أو مصادر بيانات متصلة" else "No devices or data sources connected"))
        "family" -> listOf((if (ar) "مشاركة الأسرة" else "Family sharing") to (if (ar) "لا توجد مشاركات نشطة. لا تتم مشاركة البيانات تلقائياً." else "No active shares. Data is never shared automatically."))
        "insurance" -> listOf((if (ar) "وثائق التغطية" else "Coverage documents") to (if (ar) "لا توجد وثائق تأمين مضافة" else "No coverage documents added"))
        "emergency" -> listOf((if (ar) "معلومات الطوارئ" else "Emergency information") to (if (ar) "أضف معلومات الطوارئ الاختيارية من ملفك الصحي" else "Add optional emergency information in your health profile"))
        "health-connect" -> listOf((if (ar) "Health Connect" else "Health Connect") to (if (ar) "قراءة محلية بموافقتك فقط" else "Local read access with your permission"))
        "health-goals" -> listOf((if (ar) "أهداف العافية" else "Wellness goals") to (if (ar) "لم تتم إضافة أهداف بعد" else "No goals added yet"))
        else -> emptyList()
    }
    return entries
}

fun buildDemoEntry(title: String, detail: String): Pair<String, String>? {
    val cleanTitle = title.trim()
    val cleanDetail = detail.trim()
    if (cleanTitle.isBlank() || cleanDetail.isBlank()) return null
    return cleanTitle.take(80) to cleanDetail.take(240)
}

data class AppointmentDraft(val date: String, val time: String, val visitType: String, val providerName: String = "", val providerSpecialty: String = "", val facilityName: String = "", val location: String = "", val visitMode: String = "in-person") {
    fun isValid(today: java.time.LocalDate = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Aden"))): Boolean {
        val parsedDate = runCatching { java.time.LocalDate.parse(date) }.getOrNull() ?: return false
        val parsedTime = runCatching { java.time.LocalTime.parse(time) }.getOrNull() ?: return false
        return parsedDate.isAfter(today) && parsedTime.minute in 0..59 && visitType in setOf("consultation", "follow-up", "checkup") &&
            providerName.length <= 160 && providerSpecialty.length <= 120 && facilityName.length <= 160 && location.length <= 240 && visitMode in setOf("in-person", "video", "phone")
    }
}

data class MedicationDraft(val name: String, val dose: String, val frequency: String) {
    fun isValid(): Boolean = name.trim().isNotEmpty() && dose.trim().isNotEmpty() && frequency.trim().isNotEmpty()
}
