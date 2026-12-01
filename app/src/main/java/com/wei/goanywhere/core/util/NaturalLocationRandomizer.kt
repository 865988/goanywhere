package com.wei.goanywhere.core.util

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.Wgs84Point
import java.security.SecureRandom
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

object NaturalLocationRandomizer {

    private const val METERS_PER_DEGREE_LAT = 110574.0
    private const val METERS_PER_DEGREE_LON_EQUATOR = 111320.0
    private val defaultSecureRandom = SecureRandom()

    data class OffsetResult(
        val point: Bd09Point,
        val lonOffsetMeters: Double,
        val latOffsetMeters: Double
    )

    data class LiveDriftSample(
        val point: Wgs84Point,
        val altitude: Double,
        val gpsAccuracy: Float,
        val networkAccuracy: Float,
        val satellites: Int,
        val nextDelayMillis: Long
    )

    /**
     * 使用 SecureRandom + Box-Muller 二维截断高斯分布，在 (maxLonMeters, maxLatMeters) 构成的椭圆区域内生成
     * 自然、无矩形边界特征的随机偏移坐标。
     */
    fun applyEllipticalGaussianOffset(
        origin: Bd09Point,
        maxLonMeters: Double,
        maxLatMeters: Double,
        nextUniform: () -> Double = { defaultSecureRandom.nextDouble() }
    ): OffsetResult {
        val safeMaxLon = maxLonMeters.coerceAtLeast(0.0)
        val safeMaxLat = maxLatMeters.coerceAtLeast(0.0)
        if (safeMaxLon == 0.0 && safeMaxLat == 0.0) {
            return OffsetResult(origin, 0.0, 0.0)
        }

        // 在单位圆内采样截断二维高斯分布（sigma = 0.42，约 98% 落在圆内，拒绝采样保证无边界聚集）
        var ux: Double
        var uy: Double
        var attempts = 0
        do {
            val (gx, gy) = nextGaussianPair(nextUniform)
            ux = gx * 0.42
            uy = gy * 0.42
            attempts++
        } while (ux * ux + uy * uy > 1.0 && attempts < 16)

        if (ux * ux + uy * uy > 1.0) {
            val r = sqrt(nextUniform())
            val theta = nextUniform() * 2.0 * PI
            ux = r * cos(theta)
            uy = r * sin(theta)
        }

        val lonOffset = ux * safeMaxLon
        val latOffset = uy * safeMaxLat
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

    internal fun nextGaussianPair(nextUniform: () -> Double): Pair<Double, Double> {
        val u1 = nextUniform().coerceIn(1e-12, 1.0 - 1e-12)
        val u2 = nextUniform()
        val mag = sqrt(-2.0 * ln(u1))
        val angle = 2.0 * PI * u2
        return Pair(mag * cos(angle), mag * sin(angle))
    }

    /**
     * 有状态的运行时自然微漂移生成器（Ornstein-Uhlenbeck 均值回归过程），
     * 模拟真实 GNSS 芯片静止时的平滑坐标微漂移、海拔波动、精度变化、卫星数起伏及推送节拍抖动。
     */
    class LiveDriftGenerator(
        private val nextUniform: () -> Double = { defaultSecureRandom.nextDouble() }
    ) {
        private var driftEastMeters = 0.0
        private var driftNorthMeters = 0.0
        private var driftAltitudeMeters = 0.0
        private var currentGpsAccuracy = 4.2f
        private var currentNetAccuracy = 18.0f
        private var currentSatellites = 9
        private var tickCount = 0

        fun nextSample(anchor: Wgs84Point, baseAltitude: Double): LiveDriftSample {
            tickCount++
            val (gx, gy) = nextGaussianPair(nextUniform)

            // 均值回归微漂移：每步轻微向 0 回归，同时叠加极小高斯噪声，平滑且不会漂远（约 ±2.2m 内）
            val theta = 0.08
            val sigmaMeters = 0.16
            driftEastMeters = (driftEastMeters * (1.0 - theta) + gx * sigmaMeters).coerceIn(-2.2, 2.2)
            driftNorthMeters = (driftNorthMeters * (1.0 - theta) + gy * sigmaMeters).coerceIn(-2.2, 2.2)

            val (gAlt, gAcc) = nextGaussianPair(nextUniform)
            driftAltitudeMeters = (driftAltitudeMeters * 0.92 + gAlt * 0.06).coerceIn(-0.8, 0.8)

            // 精度平滑变化
            currentGpsAccuracy = (currentGpsAccuracy * 0.9f + (4.5f + gAcc.toFloat() * 1.4f) * 0.1f)
                .coerceIn(2.5f, 8.5f)
            currentNetAccuracy = (currentNetAccuracy * 0.9f + (20.0f + gAlt.toFloat() * 5.0f) * 0.1f)
                .coerceIn(12.0f, 35.0f)

            // 卫星数每隔若干次小概率 ±1 变化（6 ~ 14 颗）
            if (tickCount % 15 == 0) {
                val r = nextUniform()
                currentSatellites = when {
                    r < 0.25 -> (currentSatellites - 1).coerceAtLeast(6)
                    r > 0.75 -> (currentSatellites + 1).coerceAtMost(14)
                    else -> currentSatellites
                }
            }

            val driftedPoint = CoordinateConverter.moveWgs84(
                origin = anchor,
                deltaEastMeters = driftEastMeters,
                deltaNorthMeters = driftNorthMeters
            )
            // 推送间隔在 85ms ~ 135ms 之间自然抖动，消除固定 100ms 机械节拍
            val nextDelay = 85L + (nextUniform() * 50.0).toLong()

            return LiveDriftSample(
                point = driftedPoint,
                altitude = baseAltitude + driftAltitudeMeters,
                gpsAccuracy = currentGpsAccuracy,
                networkAccuracy = currentNetAccuracy,
                satellites = currentSatellites,
                nextDelayMillis = nextDelay
            )
        }
    }
}
