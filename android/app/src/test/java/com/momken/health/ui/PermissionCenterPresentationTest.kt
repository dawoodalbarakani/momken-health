package com.momken.health.ui
import org.junit.Assert.assertEquals
import org.junit.Test
class PermissionCenterPresentationTest {
 private val required=setOf("steps","sleep")
 @Test fun unavailableProviderIsNotGranted()=assertEquals(HealthConnectPermissionStatus.UNAVAILABLE,healthConnectPermissionStatus(false,required,required))
 @Test fun noneGranted()=assertEquals(HealthConnectPermissionStatus.NOT_GRANTED,healthConnectPermissionStatus(true,emptySet(),required))
 @Test fun partialGrant()=assertEquals(HealthConnectPermissionStatus.PARTIAL,healthConnectPermissionStatus(true,setOf("steps"),required))
 @Test fun allGranted()=assertEquals(HealthConnectPermissionStatus.GRANTED,healthConnectPermissionStatus(true,required,required))
 @Test fun unrelatedGrantDoesNotCount()=assertEquals(HealthConnectPermissionStatus.NOT_GRANTED,healthConnectPermissionStatus(true,setOf("heart_rate"),required))
 @Test fun android10UsesAppNotificationToggleWithoutRuntimePermission()=assertEquals(true,notificationPermissionGranted(29,false,true))
 @Test fun android10DisabledNotificationsAreNotGranted()=assertEquals(false,notificationPermissionGranted(29,false,false))
 @Test fun android13RequiresRuntimePermission()=assertEquals(false,notificationPermissionGranted(33,false,true))
 @Test fun android13NeedsBothRuntimePermissionAndAppNotificationsEnabled()=assertEquals(true,notificationPermissionGranted(33,true,true))
 @Test fun android13DisabledAppNotificationsAreNotGrantedEvenWithRuntimePermission()=assertEquals(false,notificationPermissionGranted(33,true,false))
}
