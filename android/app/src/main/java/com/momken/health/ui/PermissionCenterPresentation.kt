package com.momken.health.ui

enum class HealthConnectPermissionStatus { UNAVAILABLE, NOT_GRANTED, PARTIAL, GRANTED }

fun healthConnectPermissionStatus(providerAvailable:Boolean, grantedPermissions:Set<String>, requiredPermissions:Set<String>):HealthConnectPermissionStatus {
 if (!providerAvailable || requiredPermissions.isEmpty()) return HealthConnectPermissionStatus.UNAVAILABLE
 val count=grantedPermissions.intersect(requiredPermissions).size
 return when { count==0 -> HealthConnectPermissionStatus.NOT_GRANTED; count==requiredPermissions.size -> HealthConnectPermissionStatus.GRANTED; else -> HealthConnectPermissionStatus.PARTIAL }
}

fun notificationPermissionGranted(sdkInt:Int, runtimePermissionGranted:Boolean, appNotificationsEnabled:Boolean):Boolean =
 appNotificationsEnabled && (sdkInt < 33 || runtimePermissionGranted)
