package com.wei.goanywhere.joystick

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.SearchView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.BitmapDescriptorFactory
import com.baidu.mapapi.map.MapPoi
import com.baidu.mapapi.map.MapStatus
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.map.MarkerOptions
import com.baidu.mapapi.map.MyLocationData
import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.sug.SuggestionSearch
import com.baidu.mapapi.search.sug.SuggestionSearchOption
import com.wei.goanywhere.R
import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.model.JoystickStyle
import com.wei.goanywhere.core.model.PoiSuggestion
import com.wei.goanywhere.core.model.SpeedMode
import com.wei.goanywhere.core.model.Wgs84Point
import com.wei.goanywhere.core.util.AppLogger
import com.wei.goanywhere.core.util.CoordinateConverter
import com.wei.goanywhere.core.util.SystemPermissionHelper
import com.wei.goanywhere.data.local.db.LocationHistoryEntity
import com.wei.goanywhere.data.repository.LocationHistoryRepository
import com.wei.goanywhere.data.repository.SettingsRepository
import com.wei.goanywhere.databinding.HistoryItemBinding
import com.wei.goanywhere.databinding.JoystickBinding
import com.wei.goanywhere.databinding.JoystickHistoryBinding
import com.wei.goanywhere.databinding.JoystickMapBinding
import com.wei.goanywhere.databinding.SearchPoiItemBinding
import com.wei.goanywhere.service.MockController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

class FloatingJoystickManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val mockController: MockController,
    private val settingsRepository: SettingsRepository,
    private val locationHistoryRepository: LocationHistoryRepository
) {
    private enum class OverlayMode { JOYSTICK, MAP, HISTORY, MINIMIZED }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val inflater = LayoutInflater.from(context)
    private val accentColor = ContextCompat.getColor(context, R.color.colorAccent)
    private val normalColor = ContextCompat.getColor(context, R.color.black)

    private val layoutParams = WindowManager.LayoutParams().apply {
        type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        format = PixelFormat.RGBA_8888
        flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        gravity = Gravity.START or Gravity.TOP
        width = WindowManager.LayoutParams.WRAP_CONTENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        x = 240
        y = 240
    }

    private val joystickBinding = JoystickBinding.inflate(inflater)
    private val minimizedBinding = com.wei.goanywhere.databinding.JoystickMinimizedBinding.inflate(inflater)
    private val mapBinding = JoystickMapBinding.inflate(inflater)
    private val historyBinding = JoystickHistoryBinding.inflate(inflater)

    private val markerIcon = BitmapDescriptorFactory.fromResource(R.drawable.icon_gcoding)
    private val suggestionSearch = SuggestionSearch.newInstance()
    private val poiAdapter = PoiSuggestionAdapter { poi ->
        mapBinding.mapSearchLinear.isVisible = false
        markMiniMap(LatLng(poi.bd09.latitude, poi.bd09.longitude))
    }
    private val historyAdapter = OverlayHistoryAdapter { item ->
        collapseHistorySearch()
        val originBd09 = Bd09Point(item.bd09Lng, item.bd09Lat)
        val effectiveBd09 = if (currentSettings.randomOffsetEnabled) {
            com.wei.goanywhere.core.util.NaturalLocationRandomizer.applyEllipticalGaussianOffset(
                origin = originBd09,
                maxLonMeters = currentSettings.maxLonOffsetMeters,
                maxLatMeters = currentSettings.maxLatOffsetMeters
            ).point
        } else {
            originBd09
        }
        val targetWgs = CoordinateConverter.bd09ToWgs84(effectiveBd09)
        mockController.teleport(targetWgs, currentSettings.altitude)
        currentMapLatLng = LatLng(effectiveBd09.latitude, effectiveBd09.longitude)
        showToast(context.getString(R.string.app_location_ok))
    }

    private var currentMode = OverlayMode.JOYSTICK
    private var currentSettings = AppSettings()
    private var speedMode = SpeedMode.WALK
    private var currentMapLatLng = LatLng(36.547743718042415, 117.07018449827267)
    private var markedMapLatLng: LatLng? = null
    private var allHistoryItems: List<LocationHistoryEntity> = emptyList()

    private var autoMoveJob: Job? = null
    private var moveAngleDegrees = 0.0
    private var moveRadiusRatio = 0.0
    private var hasRestoredPosition = false

    init {
        setupJoystickView()
        setupMinimizedView()
        setupMiniMapView()
        setupHistoryView()
        observeFlows()
    }

    private fun observeFlows() {
        scope.launch {
            // 先读取已持久化的摇杆坐标与样式，避免 mockController.state 抢跑导致摇杆先从 (240, 240) 闪现
            val initial = runCatching { settingsRepository.settingsFlow.first() }.getOrDefault(AppSettings())
            currentSettings = initial
            applyJoystickStyle(initial.joystickStyle)
            applyJoystickAlpha(initial.joystickAlpha)
            layoutParams.x = initial.joystickPosX
            layoutParams.y = initial.joystickPosY
            hasRestoredPosition = true

            launch {
                settingsRepository.settingsFlow.collectLatest { settings ->
                    currentSettings = settings
                    applyJoystickStyle(settings.joystickStyle)
                    applyJoystickAlpha(settings.joystickAlpha)
                }
            }
            launch {
                locationHistoryRepository.observeAll().collectLatest { list ->
                    allHistoryItems = list
                    filterHistory(historyBinding.joystickHisSearchView.query?.toString().orEmpty())
                }
            }
            launch {
                mockController.state.collectLatest { state ->
                    val bd = CoordinateConverter.wgs84ToBd09(state.currentWgs84)
                    currentMapLatLng = LatLng(bd.latitude, bd.longitude)
                    if (state.joystickVisible) {
                        show()
                    } else {
                        hide()
                    }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupMinimizedView() {
        minimizedBinding.minimizedIcon.setColorFilter(accentColor)
        minimizedBinding.root.setOnTouchListener(
            DragTouchListener(
                overlayRoot = minimizedBinding.root,
                onTap = {
                    currentMode = OverlayMode.JOYSTICK
                    show()
                }
            )
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupJoystickView() {
        val joystickDragListener = DragTouchListener(overlayRoot = joystickBinding.root)
        joystickBinding.root.setOnTouchListener(joystickDragListener)
        joystickBinding.joystickMove.setOnTouchListener(joystickDragListener)

        joystickBinding.joystickMinimize.setOnClickListener {
            currentMode = OverlayMode.MINIMIZED
            show()
        }
        joystickBinding.joystickPosition.setOnClickListener {
            currentMode = OverlayMode.MAP
            show()
        }
        joystickBinding.joystickHistory.setOnClickListener {
            currentMode = OverlayMode.HISTORY
            show()
        }

        updateSpeedButtons()
        joystickBinding.joystickWalk.setOnClickListener {
            speedMode = SpeedMode.WALK
            updateSpeedButtons()
        }
        joystickBinding.joystickRun.setOnClickListener {
            speedMode = SpeedMode.RUN
            updateSpeedButtons()
        }
        joystickBinding.joystickBike.setOnClickListener {
            speedMode = SpeedMode.BIKE
            updateSpeedButtons()
        }

        joystickBinding.joystickRocker.setListener { auto, angle, ratio ->
            handleDirection(auto, angle, ratio)
        }
        joystickBinding.joystickButton.setListener { auto, angle, ratio ->
            handleDirection(auto, angle, ratio)
        }
    }

    private fun applyJoystickStyle(style: JoystickStyle) {
        joystickBinding.joystickRocker.isVisible = style == JoystickStyle.ROCKER
        joystickBinding.joystickButton.isVisible = style == JoystickStyle.BUTTON
    }

    private fun applyJoystickAlpha(alpha: Float) {
        val clamped = alpha.coerceIn(0.3f, 1.0f)
        joystickBinding.root.alpha = clamped
        minimizedBinding.root.alpha = clamped
    }

    private fun updateAttachedOverlayLayout() {
        listOf(joystickBinding.root, minimizedBinding.root, mapBinding.root, historyBinding.root)
            .filter { it.parent != null }
            .forEach { runCatching { windowManager.updateViewLayout(it, layoutParams) } }
    }

    private fun updateSpeedButtons() {
        joystickBinding.joystickWalk.setColorFilter(if (speedMode == SpeedMode.WALK) accentColor else normalColor)
        joystickBinding.joystickRun.setColorFilter(if (speedMode == SpeedMode.RUN) accentColor else normalColor)
        joystickBinding.joystickBike.setColorFilter(if (speedMode == SpeedMode.BIKE) accentColor else normalColor)
    }

    private fun handleDirection(auto: Boolean, angleDegrees: Double, radiusRatio: Double) {
        if (radiusRatio <= 0.0) {
            autoMoveJob?.cancel()
            autoMoveJob = null
            return
        }
        moveAngleDegrees = angleDegrees
        moveRadiusRatio = radiusRatio
        if (auto) {
            if (autoMoveJob?.isActive != true) {
                autoMoveJob = scope.launch {
                    while (isActive) {
                        delay(1000L)
                        emitMoveStep()
                    }
                }
            }
        } else {
            autoMoveJob?.cancel()
            autoMoveJob = null
            emitMoveStep()
        }
    }

    private fun emitMoveStep() {
        val speed = currentSettings.speedFor(speedMode)
        val radians = Math.toRadians(moveAngleDegrees)
        val deltaEastMeters = speed * moveRadiusRatio * cos(radians)
        val deltaNorthMeters = speed * moveRadiusRatio * sin(radians)
        val bearing = (90.0 - moveAngleDegrees).toFloat()
        mockController.moveByMeters(
            speedMetersPerSec = speed,
            deltaEastMeters = deltaEastMeters,
            deltaNorthMeters = deltaNorthMeters,
            bearingDegrees = bearing
        )
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupMiniMapView() {
        val mapDragListener = DragTouchListener(overlayRoot = mapBinding.root)
        mapBinding.root.setOnTouchListener(mapDragListener)
        mapBinding.joystickMapTips.setOnTouchListener(mapDragListener)
        mapBinding.mapSearchRecyclerView.layoutManager = LinearLayoutManager(context)
        mapBinding.mapSearchRecyclerView.adapter = poiAdapter

        suggestionSearch.setOnGetSuggestionResultListener { result ->
            val items = result?.allSuggestions
                ?.mapNotNull { info ->
                    val pt = info.pt ?: return@mapNotNull null
                    PoiSuggestion(
                        name = info.key.orEmpty(),
                        address = "${info.city.orEmpty()} ${info.district.orEmpty()}".trim(),
                        bd09 = Bd09Point(pt.longitude, pt.latitude)
                    )
                }
                .orEmpty()
            if (items.isEmpty()) {
                mapBinding.mapSearchLinear.isVisible = false
            } else {
                poiAdapter.submitList(items)
                mapBinding.mapSearchLinear.isVisible = true
            }
        }

        mapBinding.joystickMapSearchView.setOnSearchClickListener {
            mapBinding.joystickMapTips.isVisible = false
            setFocusableOverlay(mapBinding.root, focusable = true)
        }
        mapBinding.joystickMapSearchView.setOnCloseListener {
            mapBinding.joystickMapTips.isVisible = true
            mapBinding.mapSearchLinear.isVisible = false
            setFocusableOverlay(mapBinding.root, focusable = false)
            false
        }
        mapBinding.joystickMapSearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false

            override fun onQueryTextChange(newText: String?): Boolean {
                if (!newText.isNullOrBlank()) {
                    runCatching {
                        suggestionSearch.requestSuggestion(
                            SuggestionSearchOption()
                                .keyword(newText)
                                .city(mockController.currentCity.value ?: "全国")
                        )
                    }.onFailure { AppLogger.e("Overlay suggestion search failed", it) }
                } else {
                    mapBinding.mapSearchLinear.isVisible = false
                }
                return true
            }
        })

        mapBinding.btnGo.setColorFilter(accentColor)
        mapBinding.btnGo.setOnClickListener {
            setFocusableOverlay(mapBinding.root, focusable = false)
            mapBinding.joystickMapTips.isVisible = true
            mapBinding.joystickMapSearchView.clearFocus()
            mapBinding.joystickMapSearchView.onActionViewCollapsed()

            val target = markedMapLatLng
            if (target == null) {
                showToast(context.getString(R.string.app_error_location))
            } else {
                currentMapLatLng = target
                markedMapLatLng = null
                val wgs = CoordinateConverter.bd09ToWgs84(Bd09Point(target.longitude, target.latitude))
                mockController.teleport(wgs, currentSettings.altitude)
                resetMiniMap()
                showToast(context.getString(R.string.app_location_ok))
            }
        }

        mapBinding.btnBack.setColorFilter(accentColor)
        mapBinding.btnBack.setOnClickListener { resetMiniMap() }

        mapBinding.mapClose.setOnClickListener {
            setFocusableOverlay(mapBinding.root, focusable = false)
            mapBinding.joystickMapTips.isVisible = true
            mapBinding.mapSearchLinear.isVisible = false
            mapBinding.joystickMapSearchView.clearFocus()
            mapBinding.joystickMapSearchView.onActionViewCollapsed()
            currentMode = OverlayMode.JOYSTICK
            show()
        }

        mapBinding.mapJoystick.showZoomControls(false)
        val baiduMap = mapBinding.mapJoystick.map
        baiduMap.mapType = BaiduMap.MAP_TYPE_NORMAL
        baiduMap.isMyLocationEnabled = true
        baiduMap.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
            override fun onMapClick(point: LatLng) = markMiniMap(point)
            override fun onMapPoiClick(poi: MapPoi) = markMiniMap(poi.position)
        })
        baiduMap.setOnMapLongClickListener { point -> markMiniMap(point) }
        baiduMap.setOnMapDoubleClickListener { point -> markMiniMap(point) }
    }

    private fun resetMiniMap() {
        val baiduMap = mapBinding.mapJoystick.map
        baiduMap.clear()
        val locData = MyLocationData.Builder()
            .latitude(currentMapLatLng.latitude)
            .longitude(currentMapLatLng.longitude)
            .build()
        baiduMap.setMyLocationData(locData)
        val status = MapStatus.Builder().target(currentMapLatLng).zoom(18f).build()
        baiduMap.animateMapStatus(MapStatusUpdateFactory.newMapStatus(status))
    }

    private fun markMiniMap(latLng: LatLng) {
        markedMapLatLng = latLng
        val baiduMap = mapBinding.mapJoystick.map
        baiduMap.clear()
        baiduMap.addOverlay(MarkerOptions().position(latLng).icon(markerIcon))
        val status = MapStatus.Builder().target(latLng).zoom(18f).build()
        baiduMap.animateMapStatus(MapStatusUpdateFactory.newMapStatus(status))
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHistoryView() {
        val historyDragListener = DragTouchListener(overlayRoot = historyBinding.root)
        historyBinding.root.setOnTouchListener(historyDragListener)
        historyBinding.joystickHisTips.setOnTouchListener(historyDragListener)
        historyBinding.joystickHisRecordRecyclerView.layoutManager = LinearLayoutManager(context)
        historyBinding.joystickHisRecordRecyclerView.adapter = historyAdapter

        historyBinding.joystickHisSearchView.setOnSearchClickListener {
            historyBinding.joystickHisTips.isVisible = false
            setFocusableOverlay(historyBinding.root, focusable = true)
        }
        historyBinding.joystickHisSearchView.setOnCloseListener {
            historyBinding.joystickHisTips.isVisible = true
            setFocusableOverlay(historyBinding.root, focusable = false)
            false
        }
        historyBinding.joystickHisSearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean = false
            override fun onQueryTextChange(newText: String?): Boolean {
                filterHistory(newText.orEmpty())
                return false
            }
        })

        historyBinding.joystickHisClose.setOnClickListener {
            collapseHistorySearch()
            currentMode = OverlayMode.JOYSTICK
            show()
        }
    }

    private fun collapseHistorySearch() {
        setFocusableOverlay(historyBinding.root, focusable = false)
        historyBinding.joystickHisSearchView.clearFocus()
        historyBinding.joystickHisSearchView.onActionViewCollapsed()
        historyBinding.joystickHisTips.isVisible = true
    }

    private fun filterHistory(query: String) {
        val filtered = if (query.isBlank()) {
            allHistoryItems
        } else {
            allHistoryItems.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
        val empty = filtered.isEmpty()
        historyBinding.joystickHisRecordNoTextview.isVisible = empty
        historyBinding.joystickHisRecordRecyclerView.isVisible = !empty
        historyAdapter.submitList(filtered)
    }

    private fun setFocusableOverlay(view: View, focusable: Boolean) {
        layoutParams.flags = if (focusable) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }
        if (view.parent != null) {
            runCatching { windowManager.updateViewLayout(view, layoutParams) }
        }
    }

    fun show() {
        val targetView = when (currentMode) {
            OverlayMode.JOYSTICK -> joystickBinding.root
            OverlayMode.MAP -> mapBinding.root
            OverlayMode.HISTORY -> historyBinding.root
            OverlayMode.MINIMIZED -> minimizedBinding.root
        }
        listOf(joystickBinding.root, minimizedBinding.root, mapBinding.root, historyBinding.root)
            .filter { it !== targetView && it.parent != null }
            .forEach { runCatching { windowManager.removeView(it) } }

        if (targetView.parent == null) {
            if (targetView === mapBinding.root) {
                resetMiniMap()
            }
            runCatching { windowManager.addView(targetView, layoutParams) }
                .onFailure { AppLogger.e("Failed to add overlay view", it) }
        }
    }

    fun hide() {
        listOf(joystickBinding.root, minimizedBinding.root, mapBinding.root, historyBinding.root)
            .filter { it.parent != null }
            .forEach { runCatching { windowManager.removeViewImmediate(it) } }
    }

    fun destroy() {
        autoMoveJob?.cancel()
        hide()
        runCatching {
            suggestionSearch.destroy()
            mapBinding.mapJoystick.map.isMyLocationEnabled = false
            mapBinding.mapJoystick.onDestroy()
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private inner class DragTouchListener(
        private val overlayRoot: View,
        private val onTap: (() -> Unit)? = null
    ) : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var lastX = 0
        private var lastY = 0

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX.toInt()
                    startY = event.rawY.toInt()
                    lastX = startX
                    lastY = startY
                }
                MotionEvent.ACTION_MOVE -> {
                    val nowX = event.rawX.toInt()
                    val nowY = event.rawY.toInt()
                    layoutParams.x += nowX - lastX
                    layoutParams.y += nowY - lastY
                    lastX = nowX
                    lastY = nowY
                    if (overlayRoot.parent != null) {
                        runCatching { windowManager.updateViewLayout(overlayRoot, layoutParams) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val dx = kotlin.math.abs(event.rawX.toInt() - startX)
                    val dy = kotlin.math.abs(event.rawY.toInt() - startY)
                    if (event.action == MotionEvent.ACTION_UP && dx < 12 && dy < 12) {
                        onTap?.invoke()
                    } else {
                        val savedX = layoutParams.x
                        val savedY = layoutParams.y
                        scope.launch {
                            settingsRepository.setJoystickPosition(savedX, savedY)
                        }
                    }
                    if (event.action == MotionEvent.ACTION_UP) {
                        view.performClick()
                    }
                }
            }
            return true
        }
    }

    private class PoiSuggestionAdapter(
        private val onClick: (PoiSuggestion) -> Unit
    ) : ListAdapter<PoiSuggestion, PoiSuggestionAdapter.VH>(DiffCallback) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = SearchPoiItemBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return VH(binding)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.bind(getItem(position))
        }

        inner class VH(private val binding: SearchPoiItemBinding) :
            RecyclerView.ViewHolder(binding.root) {
            fun bind(item: PoiSuggestion) {
                binding.poiName.text = item.name
                binding.poiAddress.text = item.address
                binding.root.setOnClickListener { onClick(item) }
            }
        }

        private object DiffCallback : DiffUtil.ItemCallback<PoiSuggestion>() {
            override fun areItemsTheSame(oldItem: PoiSuggestion, newItem: PoiSuggestion) =
                oldItem.name == newItem.name && oldItem.bd09 == newItem.bd09

            override fun areContentsTheSame(oldItem: PoiSuggestion, newItem: PoiSuggestion) =
                oldItem == newItem
        }
    }

    private class OverlayHistoryAdapter(
        private val onClick: (LocationHistoryEntity) -> Unit
    ) : ListAdapter<LocationHistoryEntity, OverlayHistoryAdapter.VH>(DiffCallback) {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val binding = HistoryItemBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return VH(binding)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.bind(getItem(position))
        }

        inner class VH(private val binding: HistoryItemBinding) :
            RecyclerView.ViewHolder(binding.root) {
            fun bind(item: LocationHistoryEntity) {
                binding.locationText.text = if (item.isPinned) "[置顶] ${item.name}" else item.name
                binding.timeText.text = SystemPermissionHelper.formatTimestamp(item.timestampMillis)
                binding.wgsLatLngText.text = String.format(
                    Locale.US,
                    "[经度:%.6f 纬度:%.6f]",
                    item.wgs84Lng,
                    item.wgs84Lat
                )
                binding.root.setOnClickListener { onClick(item) }
            }
        }

        private object DiffCallback : DiffUtil.ItemCallback<LocationHistoryEntity>() {
            override fun areItemsTheSame(oldItem: LocationHistoryEntity, newItem: LocationHistoryEntity) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: LocationHistoryEntity, newItem: LocationHistoryEntity) =
                oldItem == newItem
        }
    }
}
