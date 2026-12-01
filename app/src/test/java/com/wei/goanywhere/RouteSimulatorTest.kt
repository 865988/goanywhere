package com.wei.goanywhere

import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.RouteSimulator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RouteSimulatorTest {

    @Test
    fun distanceAndBearingAreReasonable() {
        val a = Wgs84Point(longitude = 116.4000, latitude = 39.9000)
        val b = Wgs84Point(longitude = 116.4000, latitude = 39.9010)
        val dist = RouteSimulator.distanceMeters(a, b)
        val bearing = RouteSimulator.bearingDegrees(a, b)

        assertTrue("1e-3 deg lat should be ~111m, got $dist", dist in 105.0..115.0)
        assertEquals(0f, bearing, 1.0f)
    }

    @Test
    fun runnerReachesEndInOneShotModeAndLoopsInLoopMode() {
        val waypoints = listOf(
            Wgs84Point(116.4000, 39.9000),
            Wgs84Point(116.4000, 39.9005)
        )
        val rng = Random(7)
        val oneShot = RouteSimulator.Runner(waypoints, loop = false) { rng.nextDouble() }
        var step = oneShot.advance(deltaMillis = 1000L, baseSpeedMetersPerSec = 5.0)
        assertFalse(step.finished)
        assertTrue(step.progress in 0.01f..0.99f)

        repeat(30) {
            step = oneShot.advance(deltaMillis = 1000L, baseSpeedMetersPerSec = 5.0)
        }
        assertTrue(step.finished)
        assertEquals(1f, step.progress, 1e-5f)

        val looping = RouteSimulator.Runner(waypoints, loop = true) { rng.nextDouble() }
        var loopStep = looping.advance(deltaMillis = 1000L, baseSpeedMetersPerSec = 10.0)
        repeat(20) {
            loopStep = looping.advance(deltaMillis = 1000L, baseSpeedMetersPerSec = 10.0)
            assertFalse(loopStep.finished)
        }
    }
}
