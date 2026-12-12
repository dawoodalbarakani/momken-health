package com.momken.health.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthFeatureArtworkTest {
    @Test fun everyCatalogServiceHasItsOwnNamedIllustrationFamilyAndSymbol() {
        healthFeatureCatalog.forEach { feature ->
            val style = featureArtworkStyle(feature.id)
            assertTrue("Missing family for ${feature.id}", style.family.isNotBlank())
            assertTrue("Missing symbol for ${feature.id}", style.symbol.isNotBlank())
        }
        assertEquals("calendar", featureArtworkStyle("appointments").family)
        assertEquals("medication", featureArtworkStyle("medications").family)
        assertEquals("health-connect", featureArtworkStyle("health-connect").family)
        assertEquals("devices", featureArtworkStyle("devices").family)
        val families = healthFeatureCatalog.map { featureArtworkStyle(it.id).family }
        assertEquals("Each service must have a distinct illustration family", families.size, families.toSet().size)
        assertNotEquals(featureArtworkStyle("appointments").family, featureArtworkStyle("medications").family)
        val assets = healthFeatureCatalog.map { featureIllustrationAssetName(it.id) }
        assertEquals("Every service must use its own human-scene artwork", assets.size, assets.toSet().size)
        assets.forEach { assertTrue("Illustration asset must be named", it.startsWith("health_service_")) }
        healthFeatureCatalog.forEach { feature ->
            assertTrue("Missing service information for ${feature.id}", hasServiceInfoContent(feature.id))
        }
    }
}
