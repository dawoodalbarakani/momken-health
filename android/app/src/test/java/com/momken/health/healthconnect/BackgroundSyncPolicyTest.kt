package com.momken.health.healthconnect

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundSyncPolicyTest {
    private val required = setOf("steps", "sleep")
    @Test fun backgroundSyncRequiresSeparateOptIn() { assertFalse(BackgroundSyncPolicy.canRun(false, true, true, required, required)) }
    @Test fun backgroundSyncRequiresCloudConsent() { assertFalse(BackgroundSyncPolicy.canRun(true, false, true, required, required)) }
    @Test fun backgroundSyncRequiresValidSession() { assertFalse(BackgroundSyncPolicy.canRun(true, true, false, required, required)) }
    @Test fun backgroundSyncRequiresAtLeastOneHealthPermission() { assertFalse(BackgroundSyncPolicy.canRun(true, true, true, emptySet(), required)) }
    @Test fun backgroundSyncRequiresCurrentLocalConsent() { assertFalse(BackgroundSyncPolicy.canRun(true, true, true, required, required, localConsent = false)) }
    @Test fun backgroundSyncAllowsPartialGrantedHealthPermissions() { assertTrue(BackgroundSyncPolicy.canRun(true, true, true, setOf("steps"), required, localConsent = true)) }
}
