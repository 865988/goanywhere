package com.wei.goanywhere.core.util

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.data.local.db.SavedRouteEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun compareVersions_handlesSemanticOrdering() {
        assertTrue(AppUpdateChecker.compareVersions("3.4.0", "3.3.0") > 0)
        assertTrue(AppUpdateChecker.compareVersions("3.10.0", "3.4.9") > 0)
        assertTrue(AppUpdateChecker.compareVersions("3.4.0", "3.4.0") == 0)
        assertTrue(AppUpdateChecker.compareVersions("v3.4.0", "3.4.0") == 0)
        assertTrue(AppUpdateChecker.compareVersions("3.3.9", "3.4.0") < 0)
    }

    @Test
    fun extractVersion_parsesTagAndTitle() {
        assertEquals("3.4.0", AppUpdateChecker.extractVersion("v3.4.0"))
        assertEquals("3.5.1", AppUpdateChecker.extractVersion("Latest Build (v3.5.1)"))
        assertEquals("3.0.0", AppUpdateChecker.extractVersion("v3.0.0测试"))
    }

    @Test
    fun savedRouteEntity_roundTripsWaypoints() {
        val points = listOf(
            Bd09Point(116.404, 39.915),
            Bd09Point(116.410, 39.920),
            Bd09Point(116.415, 39.925)
        )
        val serialized = SavedRouteEntity.serializeWaypoints(points)
        val restored = SavedRouteEntity.deserializeWaypoints(serialized)
        assertEquals(points.size, restored.size)
        for (i in points.indices) {
            assertEquals(points[i].longitude, restored[i].longitude, 1e-9)
            assertEquals(points[i].latitude, restored[i].latitude, 1e-9)
        }
    }
}
