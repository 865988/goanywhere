package com.wei.goanywhere.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.model.JoystickStyle
import com.wei.goanywhere.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val mockController: com.wei.goanywhere.service.MockController
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    fun setShowJoystick(show: Boolean) = viewModelScope.launch {
        settingsRepository.setShowJoystick(show)
        mockController.setJoystickVisible(show)
    }

    fun setJoystickStyle(style: JoystickStyle) = viewModelScope.launch {
        settingsRepository.setJoystickStyle(style)
    }

    fun setJoystickAlpha(alpha: Float) = viewModelScope.launch {
        settingsRepository.setJoystickAlpha(alpha)
    }

    fun setWalkSpeed(value: Double) = viewModelScope.launch {
        settingsRepository.setWalkSpeed(value)
    }

    fun setRunSpeed(value: Double) = viewModelScope.launch {
        settingsRepository.setRunSpeed(value)
    }

    fun setBikeSpeed(value: Double) = viewModelScope.launch {
        settingsRepository.setBikeSpeed(value)
    }

    fun setAltitude(value: Double) = viewModelScope.launch {
        settingsRepository.setAltitude(value)
    }

    fun setRandomOffsetEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setRandomOffsetEnabled(enabled)
    }

    fun setLiveDriftEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setLiveDriftEnabled(enabled)
    }

    fun setMaxLonOffsetMeters(value: Double) = viewModelScope.launch {
        settingsRepository.setMaxLonOffsetMeters(value)
    }

    fun setMaxLatOffsetMeters(value: Double) = viewModelScope.launch {
        settingsRepository.setMaxLatOffsetMeters(value)
    }

    fun setLogDisabled(disabled: Boolean) = viewModelScope.launch {
        settingsRepository.setLogDisabled(disabled)
    }

    fun setHistoryExpirationDays(days: Int) = viewModelScope.launch {
        settingsRepository.setHistoryExpirationDays(days)
    }
}
