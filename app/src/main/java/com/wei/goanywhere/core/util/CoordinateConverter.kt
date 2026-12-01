package com.wei.goanywhere.core.util

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.Wgs84Point
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object CoordinateConverter {
    private const val EARTH_RADIUS = 6378245.0
    private const val EE = 0.006693421622965943
    private const val X_PI = PI * 3000.0 / 180.0
    private const val METERS_PER_DEGREE_LAT = 110574.0
    private const val METERS_PER_DEGREE_LON_EQUATOR = 111320.0

    data class OffsetResult(
        val point: Bd09Point,
        val lonOffsetMeters: Double,
        val latOffsetMeters: Double
    )

    fun bd09ToWgs84(point: Bd09Point): Wgs84Point {
        val gcj = bd09ToGcj02(point.longitude, point.latitude)
        return gcj02ToWgs84(gcj.first, gcj.second)
    }

    fun wgs84ToBd09(point: Wgs84Point): Bd09Point {
        val (lng, lat) = point
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLon(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((EARTH_RADIUS * (1 - EE)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (EARTH_RADIUS / sqrtMagic * cos(radLat) * PI)
        val mgLat = lat + dLat
        val mgLng = lng + dLng

        val z = sqrt(mgLng * mgLng + mgLat * mgLat) + 0.00002 * sin(mgLat * X_PI)
        val theta = atan2(mgLat, mgLng) + 0.000003 * cos(mgLng * X_PI)
        return Bd09Point(
            longitude = z * cos(theta) + 0.0065,
            latitude = z * sin(theta) + 0.006
        )
    }

    fun bd09ToGcj02(bdLon: Double, bdLat: Double): Pair<Double, Double> {
        val x = bdLon - 0.0065
        val y = bdLat - 0.006
        val z = sqrt(x * x + y * y) - 0.00002 * sin(y * X_PI)
        val theta = atan2(y, x) - 0.000003 * cos(x * X_PI)
        return Pair(z * cos(theta), z * sin(theta))
    }

    fun gcj02ToWgs84(lng: Double, lat: Double): Wgs84Point {
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLon(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1 - EE * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((EARTH_RADIUS * (1 - EE)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (EARTH_RADIUS / sqrtMagic * cos(radLat) * PI)
        val mgLat = lat + dLat
        val mgLng = lng + dLng
        return Wgs84Point(
            longitude = lng * 2 - mgLng,
            latitude = lat * 2 - mgLat
        )
    }

    fun moveWgs84(
        origin: Wgs84Point,
        deltaEastMeters: Double,
        deltaNorthMeters: Double
    ): Wgs84Point {
        val cosLat = cos(abs(origin.latitude) * PI / 180.0).coerceAtLeast(1e-6)
        val newLng = (origin.longitude + deltaEastMeters / (METERS_PER_DEGREE_LON_EQUATOR * cosLat))
            .coerceIn(-180.0, 180.0)
        val newLat = (origin.latitude + deltaNorthMeters / METERS_PER_DEGREE_LAT)
            .coerceIn(-90.0, 90.0)
        return Wgs84Point(longitude = newLng, latitude = newLat)
    }

    fun applyRandomOffset(
        origin: Bd09Point,
        maxLonMeters: Double,
        maxLatMeters: Double,
        random: Random = Random.Default
    ): OffsetResult {
        val lonOffset = (random.nextDouble() * 2.0 - 1.0) * maxLonMeters.coerceAtLeast(0.0)
        val latOffset = (random.nextDouble() * 2.0 - 1.0) * maxLatMeters.coerceAtLeast(0.0)
        val cosLat = cos(abs(origin.latitude) * PI / 180.0).coerceAtLeast(1e-6)
        val newLng = (origin.longitude + lonOffset / (METERS_PER_DEGREE_LON_EQUATOR * cosLat))
            .coerceIn(-180.0, 180.0)
        val newLat = (origin.latitude + latOffset / METERS_PER_DEGREE_LAT)
            .coerceIn(-90.0, 90.0)
        return OffsetResult(
            point = Bd09Point(longitude = newLng, latitude = newLat),
            lonOffsetMeters = lonOffset,
            latOffsetMeters = latOffset
        )
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLon(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}
