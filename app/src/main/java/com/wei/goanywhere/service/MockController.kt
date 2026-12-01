package com.wei.goanywhere.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.wei.goanywhere.core.model.MockServiceState
import com.wei.goanywhere.core.model.SpeedMode
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.CoordinateConverter
import com.wei.goanywhere.core.util.RouteSimulator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockController @Inject constructor() {

    private val _state = MutableStateFlow(MockServiceState())
    val state: StateFlow<MockServiceState> = _state.asStateFlow()

    private val _currentCity = MutableStateFlow<String?>(null)
    val currentCity: StateFlow<String?> = _currentCity.asStateFlow()

    @Volatile
    private var routeRunner: RouteSimulator.Runner? = null

    fun updateCurrentCity(city: String?) {
        if (!city.isNullOrBlank()) {
            _currentCity.value = city
        }
    }

    fun startMock(
        context: Context,
        target: Wgs84Point,
        altitude: Double,
        showJoystick: Boolean = true
    ) {
        routeRunner = null
        _state.update {
            it.copy(
                isRunning = true,
                currentWgs84 = target,
                altitude = altitude,
                joystickVisible = showJoystick,
                isRouteRunning = false,
                isRoutePaused = false,
                routeProgress = 0f
            )
        }
        ContextCompat.startForegroundService(context, Intent(context, MockLocationService::class.java))
    }

    fun startRoute(
        context: Context,
        waypointsWgs84: List<Wgs84Point>,
        altitude: Double,
        speedMode: SpeedMode,
        speedMetersPerSec: Double,
        loop: Boolean,
        showJoystick: Boolean = true
    ) {
        if (waypointsWgs84.size < 2) return
        routeRunner = RouteSimulator.Runner(waypoints = waypointsWgs84, loop = loop)
        _state.update {
            it.copy(
                isRunning = true,
                currentWgs84 = waypointsWgs84.first(),
                altitude = altitude,
                speedMetersPerSec = speedMetersPerSec,
                bearing = RouteSimulator.bearingDegrees(waypointsWgs84[0], waypointsWgs84[1]),
                joystickVisible = showJoystick,
                isRouteRunning = true,
                isRoutePaused = false,
                routeLoopEnabled = loop,
                routeSpeedMode = speedMode,
                routeProgress = 0f
            )
        }
        ContextCompat.startForegroundService(context, Intent(context, MockLocationService::class.java))
    }

    fun toggleRoutePaused() {
        _state.update {
            if (!it.isRouteRunning) it else it.copy(isRoutePaused = !it.isRoutePaused)
        }
    }

    fun updateRouteSpeedMode(mode: SpeedMode, speedMetersPerSec: Double) {
        _state.update {
            it.copy(routeSpeedMode = mode, speedMetersPerSec = speedMetersPerSec)
        }
    }

    internal fun advanceRouteStep(deltaMillis: Long, baseSpeedMetersPerSec: Double) {
        val current = _state.value
        val runner = routeRunner ?: return
        if (!current.isRouteRunning || current.isRoutePaused) return

        val step = runner.advance(deltaMillis, baseSpeedMetersPerSec)
        _state.update {
            it.copy(
                currentWgs84 = step.point,
                bearing = step.bearingDegrees,
                speedMetersPerSec = step.speedMetersPerSec,
                routeProgress = step.progress,
                isRouteRunning = !step.finished,
                isRoutePaused = false
            )
        }
        if (step.finished) {
            routeRunner = null
        }
    }

    fun teleport(target: Wgs84Point, altitude: Double = _state.value.altitude) {
        routeRunner = null
        _state.update {
            it.copy(
                currentWgs84 = target,
                altitude = altitude,
                isRouteRunning = false,
                isRoutePaused = false
            )
        }
    }

    fun moveByMeters(
        speedMetersPerSec: Double,
        deltaEastMeters: Double,
        deltaNorthMeters: Double,
        bearingDegrees: Float
    ) {
        _state.update { current ->
            val next = CoordinateConverter.moveWgs84(
                origin = current.currentWgs84,
                deltaEastMeters = deltaEastMeters,
                deltaNorthMeters = deltaNorthMeters
            )
            current.copy(
                currentWgs84 = next,
                speedMetersPerSec = speedMetersPerSec,
                bearing = bearingDegrees
            )
        }
    }

    fun setJoystickVisible(visible: Boolean) {
        _state.update { it.copy(joystickVisible = visible) }
    }

    fun setAutoStopTimer(minutes: Int?) {
        val targetElapsed = if (minutes != null && minutes > 0) {
            android.os.SystemClock.elapsedRealtime() + minutes * 60_000L
        } else {
            null
        }
        _state.update { it.copy(autoStopAtElapsedRealtime = targetElapsed) }
    }

    fun stopMock(context: Context) {
        routeRunner = null
        _state.update {
            it.copy(
                isRunning = false,
                isRouteRunning = false,
                isRoutePaused = false,
                routeProgress = 0f,
                autoStopAtElapsedRealtime = null
            )
        }
        context.stopService(Intent(context, MockLocationService::class.java))
    }

    internal fun markStopped() {
        routeRunner = null
        _state.update {
            it.copy(
                isRunning = false,
                isRouteRunning = false,
                isRoutePaused = false,
                routeProgress = 0f,
                autoStopAtElapsedRealtime = null
            )
        }
    }
}
