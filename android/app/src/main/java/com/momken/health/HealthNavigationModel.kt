package com.momken.health

enum class HealthPage { HOME, RECORDS, PROFILE, SERVICES, FEATURE, SETTINGS, PERMISSIONS, ACTIVITY, DRUGS, PLANNER }

data class HealthNavigationItem(
    val page: HealthPage,
    val titleAr: String,
    val titleEn: String,
    val descriptionAr: String = "",
    val descriptionEn: String = ""
)

val primaryHealthNavigation = listOf(
    HealthNavigationItem(HealthPage.HOME, "الرئيسية", "Home"),
    HealthNavigationItem(HealthPage.RECORDS, "السجل الصحي", "Health records"),
    HealthNavigationItem(HealthPage.SERVICES, "الخدمات", "Services")
)

fun shouldShowBottomNavigation(page: HealthPage): Boolean = primaryHealthNavigation.any { it.page == page }

fun shouldShowSecondaryAppBar(page: HealthPage): Boolean = !shouldShowBottomNavigation(page)

val healthAppSwitcherItems = listOf(
    HealthNavigationItem(HealthPage.PROFILE, "الملف الصحي", "Health profile", "بياناتك ومعلوماتك الأساسية", "Your personal health details"),
    HealthNavigationItem(HealthPage.PLANNER, "التخطيط الصحي", "Health planner", "خططك وأهدافك الصحية", "Plans and health goals"),
    HealthNavigationItem(HealthPage.ACTIVITY, "النشاط والحركة", "Activity", "الخطوات والنوم والحركة", "Steps, sleep and movement"),
    HealthNavigationItem(HealthPage.DRUGS, "قاعدة الأدوية", "Drug catalog", "ابحث عن معلومات الأدوية", "Medicine information"),
    HealthNavigationItem(HealthPage.SETTINGS, "الإعدادات", "Settings", "اللغة والمظهر والخصوصية", "Language, theme and privacy"),
    HealthNavigationItem(HealthPage.PERMISSIONS, "مركز الصلاحيات", "Permission center", "راجع أذونات الجهاز وحالتها", "Review device permissions")
)

fun appSwitcherEntryDelayMillis(index: Int): Int = (index.coerceAtLeast(0) * 55).coerceAtMost(275)

class HealthNavigationBackStack(initialPage: HealthPage = HealthPage.HOME) {
    private val history = mutableListOf(initialPage)

    val current: HealthPage
        get() = history.last()

    val pages: List<HealthPage>
        get() = history.toList()

    fun navigate(destination: HealthPage) {
        if (destination != current) history.add(destination)
    }

    fun selectPrimary(destination: HealthPage) {
        require(primaryHealthNavigation.any { it.page == destination }) {
            "Only primary navigation destinations can reset the root"
        }
        history.clear()
        history.add(HealthPage.HOME)
        if (destination != HealthPage.HOME) history.add(destination)
    }

    fun back(): Boolean {
        if (history.size <= 1) return false
        history.removeAt(history.lastIndex)
        return true
    }
}
