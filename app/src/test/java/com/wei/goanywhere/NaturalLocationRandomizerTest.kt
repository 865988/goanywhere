package com.wei.goanywhere

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.NaturalLocationRandomizer
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

class NaturalLocationRandomizerTest {

    @Test
    fun ellipticalGaussianOffsetStaysInsideEllipseAndHasZeroNearMean() {
        val origin = Bd09Point(longitude = 121.4737, latitude = 31.2304)
        val maxLon = 15.0
        val maxLat = 20.0
        val rng = Random(2026)

        var sumLon = 0.0
        var sumLat = 0.0
        val samples = 1000

        repeat(samples) {
            val res = NaturalLocationRandomizer.applyEllipticalGaussianOffset(
                origin = origin,
                maxLonMeters = maxLon,
                maxLatMeters = maxLat,
                nextUniform = { rng.nextDouble() }
            )
            val normalizedRadiusSq =
                (res.lonOffsetMeters / maxLon).pow(2) + (res.latOffsetMeters / maxLat).pow(2)
            assertTrue("Offset must lie inside ellipse: $normalizedRadiusSq", normalizedRadiusSq <= 1.0001)
            sumLon += res.lonOffsetMeters
            sumLat += res.latOffsetMeters
        }

        // 1000 次样本均值应接近 0（无系统性偏向）
        assertTrue(abs(sumLon / samples) < 2.0)
        assertTrue(abs(sumLat / samples) < 2.5)
    }

    @Test
    fun liveDriftGeneratorProducesNaturalBoundedTelemetry() {
        val anchor = Wgs84Point(longitude = 116.40, latitude = 39.90)
        val baseAlt = 55.0
        val rng = Random(99)
        val generator = NaturalLocationRandomizer.LiveDriftGenerator { rng.nextDouble() }

        val delays = mutableSetOf<Long>()
        val accuracies = mutableSetOf<Float>()

        repeat(200) {
            val sample = generator.nextSample(anchor, baseAlt)
            assertTrue(abs(sample.altitude - baseAlt) <= 0.81)
            assertTrue(sample.gpsAccuracy in 2.5f..8.5f)
            assertTrue(sample.networkAccuracy in 12.0f..35.0f)
            assertTrue(sample.satellites in 6..14)
            assertTrue(sample.nextDelayMillis in 85L..135L)
            delays.add(sample.nextDelayMillis)
            accuracies.add(sample.gpsAccuracy)
        }

        // 确保延迟和精度不是常量，具备动态变化
        assertTrue(delays.size > 10)
        assertTrue(accuracies.size > 10)
    }
}
