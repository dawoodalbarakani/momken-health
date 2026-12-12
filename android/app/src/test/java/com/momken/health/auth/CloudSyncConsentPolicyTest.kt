package com.momken.health.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncConsentPolicyTest {
    @Test fun `no consent means no health data may be uploaded`() {
        assertFalse(CloudSyncConsentPolicy.permits(CloudSyncConsent(), "profile"))
    }

    @Test fun `consent permits only the explicitly selected data scopes`() {
        val consent = CloudSyncConsent(grantedAt = "2026-12-05T00:00:00Z", policyVersion = 3, scopes = setOf("profile"), purpose = "Personal backup")
        assertTrue(CloudSyncConsentPolicy.permits(consent, "profile"))
        assertFalse(CloudSyncConsentPolicy.permits(consent, "medical_records"))
    }

    @Test fun `revoked consent blocks all future uploads`() {
        val consent = CloudSyncConsent(grantedAt = "2026-12-05T00:00:00Z", policyVersion = 3, scopes = setOf("profile"), revokedAt = "2026-12-05T01:00:00Z", purpose = "Personal backup")
        assertFalse(CloudSyncConsentPolicy.permits(consent, "profile"))
    }

    @Test fun `Health Connect needs its own explicit local consent scope`() {
        val profileOnly = CloudSyncConsent(grantedAt = "2026-12-05T00:00:00Z", policyVersion = 3, scopes = setOf("profile"), purpose = "Health Connect")
        val healthConnect = profileOnly.copy(scopes = setOf("health_connect"))
        assertFalse(CloudSyncConsentPolicy.permits(profileOnly, "health_connect"))
        assertTrue(CloudSyncConsentPolicy.permits(healthConnect, "health_connect"))
    }

    @Test fun `policy version mismatch requires renewed consent`() {
        val consent = CloudSyncConsent(grantedAt = "2026-12-05T00:00:00Z", policyVersion = 2, scopes = setOf("profile"), purpose = "Personal backup")
        assertFalse(CloudSyncConsentPolicy.permits(consent, "profile"))
    }
}
