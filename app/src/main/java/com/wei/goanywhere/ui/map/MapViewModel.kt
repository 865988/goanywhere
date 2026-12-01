package com.wei.goanywhere.ui.map

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.LocationPoint
import com.wei.goanywhere.core.model.MockServiceState
import com.wei.goanywhere.core.model.PoiSuggestion
import com.wei.goanywhere.core.model.SpeedMode
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.BuildConfig
import com.wei.goanywhere.core.util.AppLogger
import com.wei.goanywhere.core.util.AppUpdateChecker
import com.wei.goanywhere.core.util.CoordinateConverter
import com.wei.goanywhere.core.util.GpxCodec
import com.wei.goanywhere.core.util.NaturalLocationRandomizer
import com.wei.goanywhere.core.util.RouteSimulator
import com.wei.goanywhere.core.util.SystemPermissionHelper
import com.wei.goanywhere.core.util.UpdateCheckResult
import com.wei.goanywhere.data.local.db.SavedRouteEntity
import com.wei.goanywhere.data.local.db.SearchHistoryEntity
import com.wei.goanywhere.data.repository.GeocodingRepository
import com.wei.goanywhere.data.repository.LocationHistoryRepository
import com.wei.goanywhere.data.repository.SavedRouteRepository
import com.wei.goanywhere.data.repository.SearchHistoryRepository
import com.wei.goanywhere.data.repository.SettingsRepository
import com.wei.goanywhere.data.sensor.BaiduLocationClientFlow
import com.wei.goanywhere.data.sensor.CompassSensorFlow
import com.wei.goanywhere.service.MockController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MapLayerType { NORMAL, SATELLITE }

data class SelectedPoiCard(
    val address: String,
    val bd09: Bd09Point
)

data class MapUiState(
    val mapLayerType: MapLayerType = MapLayerType.NORMAL,
    val realLocation: Bd09Point? = null,
    val locationRadius: Float = 0f,
    val compassAzimuth: Float = 0f,
    val cameraTarget: Bd09Point? = null,
    val cameraZoom: Float = 18f,
    val markedPoint: Bd09Point? = null,
    val markedName: String? = null,
    val offsetAlreadyApplied: Boolean = false,
    val selectedPoiCard: SelectedPoiCard? = null,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val suggestions: List<PoiSuggestion> = emptyList(),
    val showCoordInputDialog: Boolean = false,
    val isRouteMode: Boolean = false,
    val routeWaypoints: List<Bd09Point> = emptyList(),
    val routeTotalDistanceMeters: Double = 0.0,
    val routeSpeedMode: SpeedMode = SpeedMode.WALK,
    val routeLoopEnabled: Boolean = false
)

sealed interface MapCameraCommand {
    data class MoveTo(val point: Bd09Point, val zoom: Float? = null, val animate: Boolean = true) : MapCameraCommand
    data object ZoomIn : MapCameraCommand
    data object ZoomOut : MapCameraCommand
}

sealed interface MapUiEvent {
    data class ShowMessage(val message: String) : MapUiEvent
    data class OpenUrl(val url: String) : MapUiEvent
    data object ShowEnableGpsDialog : MapUiEvent
    data object ShowEnableOverlayDialog : MapUiEvent
    data object ShowEnableMockDialog : MapUiEvent
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val mockController: MockController,
    private val settingsRepository: SettingsRepository,
    private val locationHistoryRepository: LocationHistoryRepository,
    private val searchHistoryRepository: SearchHistoryRepository,
    private val savedRouteRepository: SavedRouteRepository,
    private val geocodingRepository: GeocodingRepository,
    private val baiduLocationClientFlow: BaiduLocationClientFlow,
    private val compassSensorFlow: CompassSensorFlow
) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    val mockState: StateFlow<MockServiceState> = mockController.state

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings()
    )

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = searchHistoryRepository
        .observeRecent()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val savedRoutes: StateFlow<List<SavedRouteEntity>> = savedRouteRepository
        .observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _cameraCommands = MutableSharedFlow<MapCameraCommand>(extraBufferCapacity = 8)
    val cameraCommands: SharedFlow<MapCameraCommand> = _cameraCommands.asSharedFlow()

    private val _events = MutableSharedFlow<MapUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<MapUiEvent> = _events.asSharedFlow()

    private val suggestionSearch: SuggestionSearch = SuggestionSearch.newInstance()
    private var isFirstLocationFix = true
    private var currentCity: String = "全国"

    init {
        suggestionSearch.setOnGetSuggestionResultListener { result ->
            val list = result?.allSuggestions
                ?.mapNotNull { info ->
                    val pt = info.pt ?: return@mapNotNull null
                    PoiSuggestion(
                        name = info.key.orEmpty(),
                        address = "${info.city.orEmpty()} ${info.district.orEmpty()}".trim(),
                        bd09 = Bd09Point(pt.longitude, pt.latitude)
                    )
                }
                .orEmpty()
            _uiState.update { it.copy(suggestions = list) }
        }

        observeRealLocation()
        observeCompass()
    }

    private fun observeRealLocation() {
        viewModelScope.launch {
            baiduLocationClientFlow.observeLocation()
                .catch { e -> AppLogger.e("Real location flow error", e) }
                .collect { update ->
                    update.city?.takeIf { it.isNotBlank() }?.let { city ->
                        currentCity = city
                        mockController.updateCurrentCity(city)
                    }
                    _uiState.update { state ->
                        val nextMarked = if (isFirstLocationFix) update.bd09 else state.markedPoint
                        state.copy(
                            realLocation = update.bd09,
                            locationRadius = update.radius,
                            markedPoint = nextMarked
                        )
                    }
                    if (isFirstLocationFix) {
                        isFirstLocationFix = false
                        _cameraCommands.tryEmit(MapCameraCommand.MoveTo(update.bd09, zoom = 18f, animate = false))
                    }
                }
        }
    }

    private fun observeCompass() {
        viewModelScope.launch {
            compassSensorFlow.observeAzimuthDegrees()
                .catch { e -> AppLogger.e("Compass flow error", e) }
                .collect { azimuth ->
                    _uiState.update { it.copy(compassAzimuth = azimuth) }
                }
        }
    }

    fun onCameraMoved(target: Bd09Point, zoom: Float) {
        _uiState.update { it.copy(cameraTarget = target, cameraZoom = zoom) }
    }

    fun setMapLayerType(type: MapLayerType) {
        _uiState.update { it.copy(mapLayerType = type) }
    }

    fun onMapSingleTap(point: Bd09Point, name: String? = null) {
        if (_uiState.value.isRouteMode) {
            val updated = _uiState.value.routeWaypoints + point
            val dist = RouteSimulator.totalDistanceMeters(updated.map { CoordinateConverter.bd09ToWgs84(it) })
            _uiState.update {
                it.copy(
                    routeWaypoints = updated,
                    routeTotalDistanceMeters = dist,
                    selectedPoiCard = null
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                markedPoint = point,
                markedName = name,
                offsetAlreadyApplied = false,
                selectedPoiCard = null
            )
        }
    }

    fun toggleRouteMode() {
        _uiState.update { it.copy(isRouteMode = !it.isRouteMode, selectedPoiCard = null) }
    }

    fun undoLastWaypoint() {
        val current = _uiState.value.routeWaypoints
        if (current.isEmpty()) return
        val updated = current.dropLast(1)
        val dist = RouteSimulator.totalDistanceMeters(updated.map { CoordinateConverter.bd09ToWgs84(it) })
        _uiState.update { it.copy(routeWaypoints = updated, routeTotalDistanceMeters = dist) }
    }

    fun clearRoute() {
        _uiState.update { it.copy(routeWaypoints = emptyList(), routeTotalDistanceMeters = 0.0) }
    }

    fun setRouteSpeedMode(mode: SpeedMode) {
        _uiState.update { it.copy(routeSpeedMode = mode) }
        val speed = settings.value.speedFor(mode)
        mockController.updateRouteSpeedMode(mode, speed)
    }

    fun setRouteLoopEnabled(enabled: Boolean) {
        _uiState.update { it.copy(routeLoopEnabled = enabled) }
    }

    fun exportRouteGpx(): String {
        val wgsPoints = _uiState.value.routeWaypoints.map { CoordinateConverter.bd09ToWgs84(it) }
        return GpxCodec.exportGpx(wgsPoints)
    }

    fun importRouteGpx(xml: String) {
        viewModelScope.launch {
            val wgsPoints = runCatching { GpxCodec.importGpx(xml) }.getOrDefault(emptyList())
            if (wgsPoints.size < 2) {
                _events.emit(MapUiEvent.ShowMessage("GPX 文件中有效路径点不足 2 个"))
                return@launch
            }
            val bdPoints = wgsPoints.map { CoordinateConverter.wgs84ToBd09(it) }
            val dist = RouteSimulator.totalDistanceMeters(wgsPoints)
            _uiState.update {
                it.copy(
                    isRouteMode = true,
                    routeWaypoints = bdPoints,
                    routeTotalDistanceMeters = dist,
                    selectedPoiCard = null
                )
            }
            _cameraCommands.tryEmit(MapCameraCommand.MoveTo(bdPoints.first(), zoom = 16f))
            _events.emit(MapUiEvent.ShowMessage("已导入 ${bdPoints.size} 个路线节点"))
        }
    }

    fun saveCurrentRoute(name: String) {
        viewModelScope.launch {
            val waypoints = _uiState.value.routeWaypoints
            if (waypoints.size < 2) {
                _events.emit(MapUiEvent.ShowMessage("至少需要 2 个节点才能保存路线"))
                return@launch
            }
            savedRouteRepository.saveRoute(
                name = name,
                waypoints = waypoints,
                distanceMeters = _uiState.value.routeTotalDistanceMeters
            )
            _events.emit(MapUiEvent.ShowMessage("常用路线已保存"))
        }
    }

    fun loadSavedRoute(route: SavedRouteEntity) {
        viewModelScope.launch {
            val points = route.toBd09Points()
            if (points.size < 2) {
                _events.emit(MapUiEvent.ShowMessage("路线数据无效"))
                return@launch
            }
            val dist = RouteSimulator.totalDistanceMeters(points.map { CoordinateConverter.bd09ToWgs84(it) })
            _uiState.update {
                it.copy(
                    isRouteMode = true,
                    routeWaypoints = points,
                    routeTotalDistanceMeters = dist,
                    selectedPoiCard = null
                )
            }
            _cameraCommands.tryEmit(MapCameraCommand.MoveTo(points.first(), zoom = 16f))
            _events.emit(MapUiEvent.ShowMessage("已加载路线「${route.name}」"))
        }
    }

    fun deleteSavedRoute(id: Long) {
        viewModelScope.launch {
            savedRouteRepository.deleteById(id)
        }
    }

    fun setAutoStopTimer(minutes: Int?) {
        mockController.setAutoStopTimer(minutes)
        viewModelScope.launch {
            val msg = if (minutes != null && minutes > 0) {
                "已设置 $minutes 分钟后自动停止模拟"
            } else {
                "已取消定时停止"
            }
            _events.emit(MapUiEvent.ShowMessage(msg))
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            _events.emit(MapUiEvent.ShowMessage("正在检查更新…"))
            when (val result = AppUpdateChecker.checkForUpdate(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.NewVersion -> {
                    _events.emit(MapUiEvent.ShowMessage("发现新版本 v${result.latestVersion}，正在前往下载"))
                    _events.emit(MapUiEvent.OpenUrl(result.releaseUrl))
                }
                UpdateCheckResult.UpToDate -> {
                    _events.emit(MapUiEvent.ShowMessage("目前已是最新版 (v${BuildConfig.VERSION_NAME})"))
                }
                is UpdateCheckResult.Failed -> {
                    _events.emit(MapUiEvent.ShowMessage("检查更新失败: ${result.message}"))
                }
            }
        }
    }

    fun startRouteSimulation(context: Context) {
        viewModelScope.launch {
            if (!SystemPermissionHelper.isNetworkAvailable(context)) {
                _events.emit(MapUiEvent.ShowMessage("网络不可用，请检查网络连接"))
                return@launch
            }
            if (!SystemPermissionHelper.isGpsOpened(context)) {
                _events.emit(MapUiEvent.ShowEnableGpsDialog)
                return@launch
            }
            val currentSettings = settings.value
            if (currentSettings.showJoystick && !SystemPermissionHelper.canDrawOverlays(context)) {
                _events.emit(MapUiEvent.ShowEnableOverlayDialog)
                return@launch
            }
            if (!SystemPermissionHelper.isAllowMockLocation(context)) {
                _events.emit(MapUiEvent.ShowEnableMockDialog)
                return@launch
            }
            val waypoints = _uiState.value.routeWaypoints
            if (waypoints.size < 2) {
                _events.emit(MapUiEvent.ShowMessage("请先在地图上添加至少 2 个路线节点"))
                return@launch
            }
            val wgsWaypoints = waypoints.map { CoordinateConverter.bd09ToWgs84(it) }
            val speedMode = _uiState.value.routeSpeedMode
            mockController.startRoute(
                context = context,
                waypointsWgs84 = wgsWaypoints,
                altitude = currentSettings.altitude,
                speedMode = speedMode,
                speedMetersPerSec = currentSettings.speedFor(speedMode),
                loop = _uiState.value.routeLoopEnabled,
                showJoystick = currentSettings.showJoystick
            )
            _events.emit(MapUiEvent.ShowMessage("路线模拟已启动"))
        }
    }

    fun toggleRoutePause() {
        mockController.toggleRoutePaused()
    }

    fun stopMock(context: Context) {
        mockController.stopMock(context)
        viewModelScope.launch {
            _events.emit(MapUiEvent.ShowMessage("模拟位置已终止"))
        }
    }

    fun onMapLongPress(point: Bd09Point) {
        _uiState.update {
            it.copy(
                markedPoint = point,
                offsetAlreadyApplied = false,
                selectedPoiCard = SelectedPoiCard(address = "正在解析地址...", bd09 = point)
            )
        }
        viewModelScope.launch {
            val address = geocodingRepository.resolveAddress(point)
            _uiState.update { state ->
                if (state.markedPoint == point) {
                    state.copy(
                        markedName = address,
                        selectedPoiCard = SelectedPoiCard(address = address, bd09 = point)
                    )
                } else state
            }
        }
    }

    fun dismissPoiCard() {
        _uiState.update { it.copy(selectedPoiCard = null) }
    }

    fun saveMarkedPoint() {
        val point = _uiState.value.markedPoint ?: return
        val nameHint = _uiState.value.markedName
        viewModelScope.launch {
            val resolved = nameHint?.takeIf { it.isNotBlank() }
                ?: geocodingRepository.resolveAddress(point)
            locationHistoryRepository.saveLocation(resolved, point)
            _events.emit(MapUiEvent.ShowMessage("位置已保存"))
        }
    }

    fun zoomIn() {
        _cameraCommands.tryEmit(MapCameraCommand.ZoomIn)
    }

    fun zoomOut() {
        _cameraCommands.tryEmit(MapCameraCommand.ZoomOut)
    }

    fun recenterToRealLocation() {
        val real = _uiState.value.realLocation
        if (real != null) {
            _uiState.update { it.copy(markedPoint = null, offsetAlreadyApplied = false, selectedPoiCard = null) }
            _cameraCommands.tryEmit(MapCameraCommand.MoveTo(real, zoom = 18f))
        }
    }

    fun openCoordInputDialog() {
        _uiState.update { it.copy(showCoordInputDialog = true) }
    }

    fun dismissCoordInputDialog() {
        _uiState.update { it.copy(showCoordInputDialog = false) }
    }

    fun submitManualCoordinates(lng: Double, lat: Double, isBd09: Boolean) {
        val bd09 = if (isBd09) {
            Bd09Point(longitude = lng, latitude = lat)
        } else {
            CoordinateConverter.wgs84ToBd09(Wgs84Point(longitude = lng, latitude = lat))
        }
        _uiState.update {
            it.copy(
                markedPoint = bd09,
                markedName = "手动输入的坐标",
                offsetAlreadyApplied = false,
                selectedPoiCard = null,
                showCoordInputDialog = false
            )
        }
        _cameraCommands.tryEmit(MapCameraCommand.MoveTo(bd09, zoom = 18f))
    }

    fun applyHistorySelection(name: String, bd09: Bd09Point, offsetMessage: String?) {
        _uiState.update {
            it.copy(
                markedPoint = bd09,
                markedName = name,
                offsetAlreadyApplied = !offsetMessage.isNullOrBlank(),
                selectedPoiCard = null
            )
        }
        _cameraCommands.tryEmit(MapCameraCommand.MoveTo(bd09, zoom = 18f))
        if (!offsetMessage.isNullOrBlank()) {
            viewModelScope.launch { _events.emit(MapUiEvent.ShowMessage(offsetMessage)) }
        }
    }

    fun onSearchActiveChange(active: Boolean) {
        _uiState.update {
            it.copy(
                isSearchActive = active,
                suggestions = if (!active) emptyList() else it.suggestions
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (query.isBlank()) {
            _uiState.update { it.copy(suggestions = emptyList()) }
        } else {
            runCatching {
                suggestionSearch.requestSuggestion(
                    SuggestionSearchOption().keyword(query).city(currentCity)
                )
            }.onFailure { AppLogger.e("Suggestion search failed", it) }
        }
    }

    fun onSearchSubmit(query: String) {
        if (query.isBlank()) return
        viewModelScope.launch { searchHistoryRepository.saveKeyword(query) }
        onSearchQueryChange(query)
    }

    fun onSuggestionSelected(suggestion: PoiSuggestion) {
        _uiState.update {
            it.copy(
                markedPoint = suggestion.bd09,
                markedName = suggestion.name,
                offsetAlreadyApplied = false,
                selectedPoiCard = null,
                isSearchActive = false,
                searchQuery = "",
                suggestions = emptyList()
            )
        }
        _cameraCommands.tryEmit(MapCameraCommand.MoveTo(suggestion.bd09, zoom = 18f))
        viewModelScope.launch {
            searchHistoryRepository.saveLocationResult(
                name = suggestion.name,
                address = suggestion.address,
                bd09 = suggestion.bd09
            )
        }
    }

    fun onSearchHistoryClicked(item: SearchHistoryEntity) {
        if (item.isLocationResult && item.bd09Lng != null && item.bd09Lat != null) {
            val pt = Bd09Point(item.bd09Lng, item.bd09Lat)
            _uiState.update {
                it.copy(
                    markedPoint = pt,
                    markedName = item.keyword,
                    offsetAlreadyApplied = false,
                    selectedPoiCard = null,
                    isSearchActive = false,
                    searchQuery = "",
                    suggestions = emptyList()
                )
            }
            _cameraCommands.tryEmit(MapCameraCommand.MoveTo(pt, zoom = 18f))
            viewModelScope.launch {
                searchHistoryRepository.saveLocationResult(item.keyword, item.description, pt)
            }
        } else {
            onSearchQueryChange(item.keyword)
        }
    }

    fun deleteSearchHistory(id: Long) {
        viewModelScope.launch { searchHistoryRepository.deleteById(id) }
    }

    fun onPrimaryActionClick(context: Context) {
        viewModelScope.launch {
            if (!SystemPermissionHelper.isNetworkAvailable(context)) {
                _events.emit(MapUiEvent.ShowMessage("网络不可用，请检查网络连接"))
                return@launch
            }
            if (!SystemPermissionHelper.isGpsOpened(context)) {
                _events.emit(MapUiEvent.ShowEnableGpsDialog)
                return@launch
            }
            val currentSettings = settings.value
            if (currentSettings.showJoystick && !SystemPermissionHelper.canDrawOverlays(context)) {
                _events.emit(MapUiEvent.ShowEnableOverlayDialog)
                return@launch
            }

            val isRunning = mockController.state.value.isRunning
            val rawTargetBd09 = _uiState.value.markedPoint
            val altitude = currentSettings.altitude

            if (isRunning) {
                if (rawTargetBd09 == null) {
                    mockController.stopMock(context)
                    _events.emit(MapUiEvent.ShowMessage("模拟位置已终止"))
                } else {
                    val effectiveBd09 = applyOffsetIfNeeded(rawTargetBd09, currentSettings)
                    val targetWgs = CoordinateConverter.bd09ToWgs84(effectiveBd09)
                    mockController.teleport(targetWgs, altitude)
                    recordPointAsync(rawTargetBd09, _uiState.value.markedName)
                    _uiState.update { it.copy(markedPoint = null, offsetAlreadyApplied = false, selectedPoiCard = null) }
                    _events.emit(MapUiEvent.ShowMessage("已传送到新位置"))
                }
            } else {
                if (!SystemPermissionHelper.isAllowMockLocation(context)) {
                    _events.emit(MapUiEvent.ShowEnableMockDialog)
                    return@launch
                }
                if (rawTargetBd09 == null) {
                    _events.emit(MapUiEvent.ShowMessage("请先点击地图位置或者搜索位置"))
                    return@launch
                }
                val effectiveBd09 = applyOffsetIfNeeded(rawTargetBd09, currentSettings)
                val targetWgs = CoordinateConverter.bd09ToWgs84(effectiveBd09)
                mockController.startMock(
                    context = context,
                    target = targetWgs,
                    altitude = altitude,
                    showJoystick = currentSettings.showJoystick
                )
                recordPointAsync(rawTargetBd09, _uiState.value.markedName)
                _uiState.update { it.copy(markedPoint = null, offsetAlreadyApplied = false, selectedPoiCard = null) }
                _events.emit(MapUiEvent.ShowMessage("模拟位置已启动"))
            }
        }
    }

    private fun applyOffsetIfNeeded(rawTarget: Bd09Point, currentSettings: AppSettings): Bd09Point {
        return if (currentSettings.randomOffsetEnabled && !_uiState.value.offsetAlreadyApplied) {
            NaturalLocationRandomizer.applyEllipticalGaussianOffset(
                origin = rawTarget,
                maxLonMeters = currentSettings.maxLonOffsetMeters,
                maxLatMeters = currentSettings.maxLatOffsetMeters
            ).point
        } else {
            rawTarget
        }
    }

    private fun recordPointAsync(bd09: Bd09Point, fallbackName: String?) {
        viewModelScope.launch {
            val address = geocodingRepository.resolveAddress(bd09, fallbackName)
            locationHistoryRepository.saveLocation(address, bd09)
        }
    }

    override fun onCleared() {
        runCatching { suggestionSearch.destroy() }
        super.onCleared()
    }
}
