package com.wei.goanywhere.data.repository

import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.model.JoystickStyle
import com.wei.goanywhere.data.local.datastore.SettingsDataStore
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: SettingsDataStore
) {
    val settingsFlow: Flow<AppSettings> = dataStore.settingsFlow

    suspend fun setShowJoystick(show: Boolean) = dataStore.setShowJoystick(show)
    suspend fun setJoystickStyle(style: JoystickStyle) = dataStore.setJoystickStyle(style)
    suspend fun setJoystickAlpha(alpha: Float) = dataStore.setJoystickAlpha(alpha)
    suspend fun setJoystickPosition(x: Int, y: Int) = dataStore.setJoystickPosition(x, y)
    suspend fun setWalkSpeed(speed: Double) = dataStore.setWalkSpeed(speed)
    suspend fun setRunSpeed(speed: Double) = dataStore.setRunSpeed(speed)
    suspend fun setBikeSpeed(speed: Double) = dataStore.setBikeSpeed(speed)
    suspend fun setAltitude(altitude: Double) = dataStore.setAltitude(altitude)
    suspend fun setRandomOffsetEnabled(enabled: Boolean) = dataStore.setRandomOffsetEnabled(enabled)
    suspend fun setLiveDriftEnabled(enabled: Boolean) = dataStore.setLiveDriftEnabled(enabled)
    suspend fun setMaxLonOffsetMeters(meters: Double) = dataStore.setMaxLonOffsetMeters(meters)
    suspend fun setMaxLatOffsetMeters(meters: Double) = dataStore.setMaxLatOffsetMeters(meters)
    suspend fun setLogDisabled(disabled: Boolean) = dataStore.setLogDisabled(disabled)
    suspend fun setHistoryExpirationDays(days: Int) = dataStore.setHistoryExpirationDays(days)
    suspend fun setAgreementAccepted(accepted: Boolean) = dataStore.setAgreementAccepted(accepted)
}
