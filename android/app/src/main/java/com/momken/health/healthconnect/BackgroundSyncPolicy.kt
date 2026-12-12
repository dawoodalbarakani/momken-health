package com.momken.health.healthconnect

object BackgroundSyncPolicy {
    fun canRun(
        backgroundEnabled: Boolean,
        cloudConsent: Boolean,
        sessionValid: Boolean,
        grantedPermissions: Set<String>,
        requiredPermissions: Set<String>,
        localConsent: Boolean = false
    ): Boolean = backgroundEnabled && cloudConsent && sessionValid && localConsent && grantedPermissions.intersect(requiredPermissions).isNotEmpty()
}
