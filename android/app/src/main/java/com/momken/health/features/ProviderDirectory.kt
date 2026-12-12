package com.momken.health.features

data class DemoProvider(val id: String, val nameAr: String, val nameEn: String, val specialtyAr: String, val specialtyEn: String, val workplaceAr: String, val workplaceEn: String, val experienceYears: Int, val rating: String)

val demoProviders = listOf(
    DemoProvider("p1", "د. سارة العريقي", "Dr. Sarah Al-Areqi", "طب الأسرة", "Family medicine", "عيادة الرعاية النموذجية", "Demo Care Clinic", 12, "4.9"),
    DemoProvider("p2", "د. أحمد الحكيمي", "Dr. Ahmed Al-Hakimi", "أمراض القلب", "Cardiology", "مركز القلب النموذجي", "Demo Heart Center", 15, "4.8"),
    DemoProvider("p3", "د. مريم الشامي", "Dr. Maryam Al-Shami", "طب الأطفال", "Pediatrics", "مركز الأسرة النموذجي", "Demo Family Center", 9, "4.9"),
    DemoProvider("p4", "د. خالد النجار", "Dr. Khaled Al-Najjar", "الأمراض الجلدية", "Dermatology", "عيادة الجلدية النموذجية", "Demo Dermatology Clinic", 11, "4.7")
)

fun filterDemoProviders(query: String, language: String): List<DemoProvider> {
    val term = query.trim().lowercase()
    if (term.isBlank()) return demoProviders
    return demoProviders.filter { provider ->
        val fields = if (language == "ar") listOf(provider.nameAr, provider.specialtyAr, provider.workplaceAr) else listOf(provider.nameEn, provider.specialtyEn, provider.workplaceEn)
        fields.any { it.lowercase().contains(term) }
    }
}
