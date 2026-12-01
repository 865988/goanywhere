package com.wei.goanywhere.core.model

data class MockServiceState(
    val isRunning: Boolean = false,
    val currentWgs84: Wgs84Point = LocationPoint.DEFAULT_WGS84,
    val altitude: Double = LocationPoint.DEFAULT_ALTITUDE,
    val speedMetersPerSec: Double = 1.2,
    val bearing: Float = 0f,
    val joystickVisible: Boolean = true,
    val isRouteRunning: Boolean = false,
    val isRoutePaused: Boolean = false,
    val routeLoopEnabled: Boolean = false,
    val routeSpeedMode: SpeedMode = SpeedMode.WALK,
    val routeProgress: Float = 0f,
    val autoStopAtElapsedRealtime: Long? = null
)
