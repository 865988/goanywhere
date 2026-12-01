package com.wei.goanywhere.core.util

import com.wei.goanywhere.core.model.Wgs84Point
import java.security.SecureRandom
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object RouteSimulator {

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private val defaultSecureRandom = SecureRandom()

    data class RouteStep(
        val point: Wgs84Point,
        val bearingDegrees: Float,
        val speedMetersPerSec: Double,
        val progress: Float,
        val finished: Boolean
    )

    fun distanceMeters(a: Wgs84Point, b: Wgs84Point): Double {
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val sinHalfLat = sin(dLat / 2.0)
        val sinHalfLon = sin(dLon / 2.0)
        val h = sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
        return 2.0 * EARTH_RADIUS_METERS * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
    }

    fun totalDistanceMeters(points: List<Wgs84Point>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.lastIndex) {
            total += distanceMeters(points[i], points[i + 1])
        }
        return total
    }

    fun bearingDegrees(from: Wgs84Point, to: Wgs84Point): Float {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        var deg = Math.toDegrees(atan2(y, x))
        if (deg < 0.0) deg += 360.0
        return deg.toFloat()
    }

    class Runner(
        private val waypoints: List<Wgs84Point>,
        private val loop: Boolean,
        private val nextUniform: () -> Double = { defaultSecureRandom.nextDouble() }
    ) {
        private val segmentLengths: DoubleArray = if (waypoints.size >= 2) {
            DoubleArray(waypoints.size - 1) { i -> distanceMeters(waypoints[i], waypoints[i + 1]) }
        } else {
            DoubleArray(0)
        }
        private val totalLength: Double = segmentLengths.sum()
        private var traveledMeters: Double = 0.0
        private var speedFactor: Double = 1.0

        fun advance(deltaMillis: Long, baseSpeedMetersPerSec: Double): RouteStep {
            if (waypoints.isEmpty()) {
                return RouteStep(
                    point = Wgs84Point(0.0, 0.0),
                    bearingDegrees = 0f,
                    speedMetersPerSec = 0.0,
                    progress = 1f,
                    finished = true
                )
            }
            if (waypoints.size == 1 || totalLength <= 0.01) {
                return RouteStep(
                    point = waypoints.last(),
                    bearingDegrees = 0f,
                    speedMetersPerSec = 0.0,
                    progress = 1f,
                    finished = !loop
                )
            }

            // 平滑速度微波动（±10%），避免匀速机械轨迹
            val jitter = (nextUniform() * 2.0 - 1.0) * 0.04
            speedFactor = (speedFactor * 0.85 + (1.0 + jitter) * 0.15).coerceIn(0.90, 1.10)
            val effectiveSpeed = (baseSpeedMetersPerSec * speedFactor).coerceAtLeast(0.1)
            val stepMeters = effectiveSpeed * (deltaMillis.coerceAtLeast(0L) / 1000.0)

            traveledMeters += stepMeters
            var finished = false
            if (traveledMeters >= totalLength) {
                if (loop) {
                    traveledMeters %= totalLength
                } else {
                    traveledMeters = totalLength
                    finished = true
                }
            }

            var remaining = traveledMeters
            var segIndex = 0
            while (segIndex < segmentLengths.lastIndex && remaining > segmentLengths[segIndex]) {
                remaining -= segmentLengths[segIndex]
                segIndex++
            }

            val start = waypoints[segIndex]
            val end = waypoints[segIndex + 1]
            val segLen = segmentLengths[segIndex].coerceAtLeast(1e-6)
            val ratio = (remaining / segLen).coerceIn(0.0, 1.0)

            val point = Wgs84Point(
                longitude = start.longitude + (end.longitude - start.longitude) * ratio,
                latitude = start.latitude + (end.latitude - start.latitude) * ratio
            )
            val bearing = bearingDegrees(start, end)
            val progress = (traveledMeters / totalLength).toFloat().coerceIn(0f, 1f)

            return RouteStep(
                point = point,
                bearingDegrees = bearing,
                speedMetersPerSec = if (finished) 0.0 else effectiveSpeed,
                progress = progress,
                finished = finished
            )
        }
    }
}
