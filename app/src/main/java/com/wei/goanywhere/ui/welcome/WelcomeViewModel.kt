package com.wei.goanywhere.ui.welcome

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wei.goanywhere.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WelcomeUiState(
    val agreementRead: Boolean = false,
    val privacyRead: Boolean = false,
    val showAgreementDialog: Boolean = false,
    val showPrivacyDialog: Boolean = false
) {
    val canProceed: Boolean get() = agreementRead && privacyRead
}

@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WelcomeUiState())
    val uiState: StateFlow<WelcomeUiState> = _uiState.asStateFlow()

    fun openAgreementDialog() = _uiState.update { it.copy(showAgreementDialog = true) }
    fun openPrivacyDialog() = _uiState.update { it.copy(showPrivacyDialog = true) }

    fun onAgreementDecision(accepted: Boolean) {
        _uiState.update { it.copy(agreementRead = accepted, showAgreementDialog = false) }
        persistIfBothAccepted()
    }

    fun onPrivacyDecision(accepted: Boolean) {
        _uiState.update { it.copy(privacyRead = accepted, showPrivacyDialog = false) }
        persistIfBothAccepted()
    }

    fun toggleCheck(checked: Boolean) {
        if (!checked) {
            _uiState.update { it.copy(agreementRead = false, privacyRead = false) }
            viewModelScope.launch { settingsRepository.setAgreementAccepted(false) }
        }
    }

    private fun persistIfBothAccepted() {
        val state = _uiState.value
        if (state.canProceed) {
            viewModelScope.launch {
                settingsRepository.setAgreementAccepted(true)
            }
        }
    }
}
