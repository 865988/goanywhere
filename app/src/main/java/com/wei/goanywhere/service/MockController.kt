package com.wei.goanywhere.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.wei.goanywhere.core.model.MockServiceState
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.CoordinateConverter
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

    fun updateCurrentCity(city: String?) {
        if (!city.isNullOrBlank()) {
            _currentCity.value = city
        }
    }

    fun startMock(context: Context, target: Wgs84Point, altitude: Double) {
        _state.update {
            it.copy(
                isRunning = true,
                currentWgs84 = target,
                altitude = altitude,
                joystickVisible = true
            )
        }
        val intent = Intent(context, MockLocationService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun teleport(target: Wgs84Point, altitude: Double = _state.value.altitude) {
        _state.update {
            it.copy(
                currentWgs84 = target,
                altitude = altitude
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

    fun stopMock(context: Context) {
        _state.update { it.copy(isRunning = false) }
        context.stopService(Intent(context, MockLocationService::class.java))
    }

    internal fun markStopped() {
        _state.update { it.copy(isRunning = false) }
    }
}
