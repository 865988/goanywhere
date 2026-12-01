package com.zcshou.gogogo.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zcshou.gogogo.core.model.AppSettings
import com.zcshou.gogogo.core.model.Bd09Point
import com.zcshou.gogogo.core.util.CoordinateConverter
import com.zcshou.gogogo.data.local.db.LocationHistoryEntity
import com.zcshou.gogogo.data.repository.LocationHistoryRepository
import com.zcshou.gogogo.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class SelectedHistoryPoint(
    val name: String,
    val bd09: Bd09Point,
    val offsetMessage: String?
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val locationHistoryRepository: LocationHistoryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val items: StateFlow<List<LocationHistoryEntity>> = _query
        .flatMapLatest { q -> locationHistoryRepository.search(q) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            val currentSettings = settingsRepository.settingsFlow.first()
            locationHistoryRepository.purgeExpired(currentSettings.historyExpirationDays)
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun prepareSelection(item: LocationHistoryEntity): SelectedHistoryPoint {
        val origin = Bd09Point(item.bd09Lng, item.bd09Lat)
        val currentSettings = settings.value
        return if (currentSettings.randomOffsetEnabled) {
            val result = CoordinateConverter.applyRandomOffset(
                origin = origin,
                maxLonMeters = currentSettings.maxLonOffsetMeters,
                maxLatMeters = currentSettings.maxLatOffsetMeters
            )
            SelectedHistoryPoint(
                name = item.name,
                bd09 = result.point,
                offsetMessage = String.format(
                    Locale.US,
                    "经度偏移: %.2f米, 纬度偏移: %.2f米",
                    result.lonOffsetMeters,
                    result.latOffsetMeters
                )
            )
        } else {
            SelectedHistoryPoint(name = item.name, bd09 = origin, offsetMessage = null)
        }
    }

    fun rename(id: Long, newName: String) {
        viewModelScope.launch {
            locationHistoryRepository.rename(id, newName)
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            locationHistoryRepository.deleteById(id)
        }
    }

    fun deleteAll() {
        viewModelScope.launch {
            locationHistoryRepository.deleteAll()
        }
    }
}
