package com.momken.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthNavigationModelTest {
    @Test fun primaryNavigationHasThreeContentTabsAndSwitcherMakesFourActions() {
        assertEquals(3, primaryHealthNavigation.size)
        assertEquals(listOf(HealthPage.HOME, HealthPage.RECORDS, HealthPage.SERVICES), primaryHealthNavigation.map { it.page })
        assertEquals(4, primaryHealthNavigation.size + 1)
    }

    @Test fun bottomNavigationIsVisibleOnlyOnPrimaryScreens() {
        assertTrue(shouldShowBottomNavigation(HealthPage.HOME))
        assertTrue(shouldShowBottomNavigation(HealthPage.RECORDS))
        assertTrue(shouldShowBottomNavigation(HealthPage.SERVICES))
        assertFalse(shouldShowBottomNavigation(HealthPage.PROFILE))
        assertFalse(shouldShowBottomNavigation(HealthPage.DRUGS))
        assertFalse(shouldShowBottomNavigation(HealthPage.FEATURE))
    }

    @Test fun secondaryScreensHaveBackAppBarAndPrimaryScreensDoNot() {
        assertFalse(shouldShowSecondaryAppBar(HealthPage.HOME))
        assertFalse(shouldShowSecondaryAppBar(HealthPage.RECORDS))
        assertFalse(shouldShowSecondaryAppBar(HealthPage.SERVICES))
        assertTrue(shouldShowSecondaryAppBar(HealthPage.PROFILE))
        assertTrue(shouldShowSecondaryAppBar(HealthPage.SETTINGS))
    }

    @Test fun appSwitcherEntryAnimationIsStaggeredAndBounded() {
        assertEquals(0, appSwitcherEntryDelayMillis(0))
        assertEquals(55, appSwitcherEntryDelayMillis(1))
        assertEquals(275, appSwitcherEntryDelayMillis(5))
        assertEquals(275, appSwitcherEntryDelayMillis(20))
        assertEquals(0, appSwitcherEntryDelayMillis(-1))
    }

    @Test fun appSwitcherContainsOnlySecondaryDestinations() {
        assertTrue(healthAppSwitcherItems.isNotEmpty())
        assertFalse(healthAppSwitcherItems.any { item -> primaryHealthNavigation.any { it.page == item.page } })
        assertEquals(healthAppSwitcherItems.size, healthAppSwitcherItems.map { it.page }.distinct().size)
    }

    @Test fun appSwitcherDoesNotExposeSystemDrugCatalogAdministration() {
        assertTrue(healthAppSwitcherItems.none { it.titleAr.contains("إدارة") || it.titleEn.contains("administration", ignoreCase = true) })
        assertTrue(healthAppSwitcherItems.any { it.page == HealthPage.DRUGS })
    }

    @Test fun everyAppSwitcherDestinationHasBilingualSupportingCopy() {
        assertTrue(healthAppSwitcherItems.all { it.descriptionAr.isNotBlank() && it.descriptionEn.isNotBlank() })
    }

    @Test fun appSwitcherNavigationCanReturnThroughPreviousSections() {
        val navigation = HealthNavigationBackStack()
        navigation.navigate(HealthPage.PROFILE)
        navigation.navigate(HealthPage.SETTINGS)
        assertEquals(HealthPage.SETTINGS, navigation.current)
        assertTrue(navigation.back())
        assertEquals(HealthPage.PROFILE, navigation.current)
        assertTrue(navigation.back())
        assertEquals(HealthPage.HOME, navigation.current)
        assertFalse(navigation.back())
    }

    @Test fun selectingCurrentDestinationDoesNotDuplicateHistory() {
        val navigation = HealthNavigationBackStack()
        navigation.navigate(HealthPage.PROFILE)
        navigation.navigate(HealthPage.PROFILE)
        assertEquals(listOf(HealthPage.HOME, HealthPage.PROFILE), navigation.pages)
    }

    @Test fun primaryNavigationResetsHistoryToItsRootDestination() {
        val navigation = HealthNavigationBackStack()
        navigation.navigate(HealthPage.PROFILE)
        navigation.navigate(HealthPage.SETTINGS)
        navigation.selectPrimary(HealthPage.RECORDS)
        assertEquals(listOf(HealthPage.HOME, HealthPage.RECORDS), navigation.pages)
        assertTrue(navigation.back())
        assertEquals(HealthPage.HOME, navigation.current)
    }
}
