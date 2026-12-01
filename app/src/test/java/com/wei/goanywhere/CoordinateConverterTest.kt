package com.wei.goanywhere

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.CoordinateConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CoordinateConverterTest {

    @Test
    fun bd09AndWgs84RoundTripIsAccurate() {
        val originalWgs = Wgs84Point(longitude = 116.397428, latitude = 39.90923)
        val bd09 = CoordinateConverter.wgs84ToBd09(originalWgs)
        val backToWgs = CoordinateConverter.bd09ToWgs84(bd09)

        assertEquals(originalWgs.longitude, backToWgs.longitude, 1e-4)
        assertEquals(originalWgs.latitude, backToWgs.latitude, 1e-4)
    }

    @Test
    fun moveWgs84MovesInExpectedDirections() {
        val origin = Wgs84Point(longitude = 117.0, latitude = 36.0)
        val moved = CoordinateConverter.moveWgs84(
            origin = origin,
            deltaEastMeters = 100.0,
            deltaNorthMeters = 100.0
        )

        assertTrue(moved.longitude > origin.longitude)
        assertTrue(moved.latitude > origin.latitude)
        assertEquals(origin.latitude + 100.0 / 110574.0, moved.latitude, 1e-9)
    }

    @Test
    fun applyRandomOffsetStaysWithinConfiguredBounds() {
        val origin = Bd09Point(longitude = 121.4737, latitude = 31.2304)
        val random = Random(42)
        repeat(50) {
            val result = CoordinateConverter.applyRandomOffset(
                origin = origin,
                maxLonMeters = 15.0,
                maxLatMeters = 20.0,
                random = random
            )
            assertTrue(abs(result.lonOffsetMeters) <= 15.0)
            assertTrue(abs(result.latOffsetMeters) <= 20.0)
        }
    }
}
