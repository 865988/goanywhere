package com.wei.goanywhere.ui.map

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wei.goanywhere.BuildConfig
import com.wei.goanywhere.R
import com.wei.goanywhere.core.model.SpeedMode
import com.wei.goanywhere.core.util.ShareHelper
import com.wei.goanywhere.core.util.SystemPermissionHelper
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ActivePromptDialog {
    NONE,
    ENABLE_GPS,
    ENABLE_OVERLAY,
    ENABLE_MOCK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: MapViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mockState by viewModel.mockState.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val savedRoutes by viewModel.savedRoutes.collectAsStateWithLifecycle()

    var activeDialog by remember { mutableStateOf(ActivePromptDialog.NONE) }
    var showTimerDialog by remember { mutableStateOf(false) }
    var showSaveRouteDialog by remember { mutableStateOf(false) }
    var showSavedRoutesDialog by remember { mutableStateOf(false) }

    val exportGpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gpx+xml")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(viewModel.exportRouteGpx().toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                Toast.makeText(context, "GPX 路线已导出", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "导出失败: ${it.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importGpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    .orEmpty()
            }.onSuccess { xml ->
                viewModel.importRouteGpx(xml)
            }.onFailure {
                Toast.makeText(context, "读取 GPX 文件失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is MapUiEvent.ShowMessage -> {
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(
                            message = event.message,
                            duration = SnackbarDuration.Short
                        )
                    }
                }
                is MapUiEvent.OpenUrl -> {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.url)))
                    }
                }
                MapUiEvent.ShowEnableGpsDialog -> activeDialog = ActivePromptDialog.ENABLE_GPS
                MapUiEvent.ShowEnableOverlayDialog -> activeDialog = ActivePromptDialog.ENABLE_OVERLAY
                MapUiEvent.ShowEnableMockDialog -> activeDialog = ActivePromptDialog.ENABLE_MOCK
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            ModalDrawerSheet {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.nav_app_tips),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_menu_history)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenHistory()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_menu_settings)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.DeveloperMode, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_menu_dev)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        if (!SystemPermissionHelper.isDeveloperOptionsEnabled(context)) {
                            activeDialog = ActivePromptDialog.ENABLE_MOCK
                        } else {
                            runCatching { context.startActivity(SystemPermissionHelper.developerSettingsIntent()) }
                                .onFailure { activeDialog = ActivePromptDialog.ENABLE_MOCK }
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.BugReport, contentDescription = null) },
                    label = { Text(stringResource(R.string.nav_menu_feedback)) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/865988/goanywhere/issues"))
                            )
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Default.SystemUpdate, contentDescription = null) },
                    label = { Text("检查更新") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        viewModel.checkForUpdate()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
        Scaffold { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                BaiduMapComposable(
                    layerType = uiState.mapLayerType,
                    realLocation = uiState.realLocation,
                    locationRadius = uiState.locationRadius,
                    compassAzimuth = uiState.compassAzimuth,
                    initialCameraTarget = uiState.cameraTarget,
                    initialCameraZoom = uiState.cameraZoom,
                    markedPoint = if (uiState.isRouteMode) null else uiState.markedPoint,
                    routeWaypoints = uiState.routeWaypoints,
                    cameraCommands = viewModel.cameraCommands,
                    onCameraMoved = viewModel::onCameraMoved,
                    onMapClick = viewModel::onMapSingleTap,
                    onMapLongClick = viewModel::onMapLongPress,
                    modifier = Modifier.fillMaxSize()
                )

                // 顶部搜索栏 + 实时模拟状态条
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = uiState.searchQuery,
                                onQueryChange = viewModel::onSearchQueryChange,
                                onSearch = viewModel::onSearchSubmit,
                                expanded = uiState.isSearchActive,
                                onExpandedChange = viewModel::onSearchActiveChange,
                                placeholder = { Text(stringResource(R.string.app_search_tips)) },
                                leadingIcon = {
                                    if (uiState.isSearchActive) {
                                        IconButton(onClick = { viewModel.onSearchActiveChange(false) }) {
                                            Icon(Icons.Default.Close, contentDescription = "关闭搜索")
                                        }
                                    } else {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Default.Menu, contentDescription = "打开菜单")
                                        }
                                    }
                                },
                                trailingIcon = {
                                    if (uiState.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                            Icon(Icons.Default.Close, contentDescription = "清除")
                                        }
                                    } else {
                                        Icon(Icons.Default.Search, contentDescription = null)
                                    }
                                }
                            )
                        },
                        expanded = uiState.isSearchActive,
                        onExpandedChange = viewModel::onSearchActiveChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (uiState.isSearchActive) 0.dp else 12.dp)
                    ) {
                        if (uiState.searchQuery.isBlank()) {
                            if (searchHistory.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("暂无搜索历史", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                LazyColumn {
                                    items(searchHistory, key = { it.id }) { item ->
                                        ListItem(
                                            headlineContent = { Text(item.keyword, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            supportingContent = { Text(item.description, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingContent = {
                                                Icon(
                                                    if (item.isLocationResult) Icons.Default.LocationOn else Icons.Default.History,
                                                    contentDescription = null
                                                )
                                            },
                                            trailingContent = {
                                                IconButton(onClick = { viewModel.deleteSearchHistory(item.id) }) {
                                                    Icon(Icons.Default.Delete, contentDescription = "删除")
                                                }
                                            },
                                            modifier = Modifier.clickable { viewModel.onSearchHistoryClicked(item) }
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn {
                                items(uiState.suggestions) { poi ->
                                    ListItem(
                                        headlineContent = { Text(poi.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        supportingContent = { Text(poi.address, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingContent = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                        modifier = Modifier.clickable { viewModel.onSuggestionSelected(poi) }
                                    )
                                }
                            }
                        }
                    }

                    // 实时模拟运行状态条
                    if (!uiState.isSearchActive && mockState.isRunning) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                            shape = MaterialTheme.shapes.medium,
                            tonalElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val baseTitle = when {
                                        mockState.isRouteRunning && mockState.isRoutePaused ->
                                            "路线已暂停 (${(mockState.routeProgress * 100).toInt()}%)"
                                        mockState.isRouteRunning ->
                                            "路线模拟中 (${(mockState.routeProgress * 100).toInt()}%)"
                                        else -> "模拟定位运行中"
                                    }
                                    val timerSuffix = mockState.autoStopAtElapsedRealtime?.let { stopAt ->
                                        val remainMin = ((stopAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L) + 59_999L) / 60_000L
                                        " · ${remainMin}分后停"
                                    }.orEmpty()
                                    Text(
                                        text = baseTitle + timerSuffix,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "WGS84: %.5f, %.5f",
                                            mockState.currentWgs84.longitude,
                                            mockState.currentWgs84.latitude
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                IconButton(onClick = { showTimerDialog = true }) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = "定时停止",
                                        tint = if (mockState.autoStopAtElapsedRealtime != null) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        }
                                    )
                                }
                                if (mockState.isRouteRunning) {
                                    IconButton(onClick = viewModel::toggleRoutePause) {
                                        Icon(
                                            if (mockState.isRoutePaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                            contentDescription = if (mockState.isRoutePaused) "继续" else "暂停"
                                        )
                                    }
                                }
                                TextButton(onClick = { viewModel.stopMock(context) }) {
                                    Text("停止")
                                }
                            }
                        }
                    }
                }

                // 右侧地图工具栏
                if (!uiState.isSearchActive) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = viewModel::toggleRouteMode,
                            containerColor = if (uiState.isRouteMode) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (uiState.isRouteMode) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.AltRoute, contentDescription = "路线模拟")
                        }
                        SmallFloatingActionButton(
                            onClick = {
                                val next = if (uiState.mapLayerType == MapLayerType.NORMAL) {
                                    MapLayerType.SATELLITE
                                } else {
                                    MapLayerType.NORMAL
                                }
                                viewModel.setMapLayerType(next)
                            }
                        ) {
                            Icon(Icons.Default.Layers, contentDescription = "切换图层")
                        }
                        SmallFloatingActionButton(onClick = viewModel::openCoordInputDialog) {
                            Icon(Icons.Default.EditLocationAlt, contentDescription = stringResource(R.string.input_button))
                        }
                        SmallFloatingActionButton(onClick = viewModel::zoomIn) {
                            Icon(Icons.Default.Add, contentDescription = stringResource(R.string.zoom_in))
                        }
                        SmallFloatingActionButton(onClick = viewModel::zoomOut) {
                            Icon(Icons.Default.Remove, contentDescription = stringResource(R.string.zoom_out))
                        }
                        SmallFloatingActionButton(onClick = viewModel::recenterToRealLocation) {
                            Icon(Icons.Default.MyLocation, contentDescription = stringResource(R.string.cur_position))
                        }
                    }

                    // 路线规划底部面板
                    if (uiState.isRouteMode) {
                        ElevatedCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "路线模拟（点击地图添加节点）",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        val distText = if (uiState.routeTotalDistanceMeters >= 1000.0) {
                                            String.format(Locale.US, "%.2f km", uiState.routeTotalDistanceMeters / 1000.0)
                                        } else {
                                            String.format(Locale.US, "%.0f m", uiState.routeTotalDistanceMeters)
                                        }
                                        Text(
                                            text = "节点: ${uiState.routeWaypoints.size} · 总距离: $distText",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = viewModel::undoLastWaypoint) {
                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "撤销节点")
                                    }
                                    IconButton(onClick = viewModel::clearRoute) {
                                        Icon(Icons.Default.Delete, contentDescription = "清空路线")
                                    }
                                    IconButton(onClick = viewModel::toggleRouteMode) {
                                        Icon(Icons.Default.Close, contentDescription = "退出路线模式")
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = uiState.routeSpeedMode == SpeedMode.WALK,
                                        onClick = { viewModel.setRouteSpeedMode(SpeedMode.WALK) },
                                        label = { Text("步行") }
                                    )
                                    FilterChip(
                                        selected = uiState.routeSpeedMode == SpeedMode.RUN,
                                        onClick = { viewModel.setRouteSpeedMode(SpeedMode.RUN) },
                                        label = { Text("跑步") }
                                    )
                                    FilterChip(
                                        selected = uiState.routeSpeedMode == SpeedMode.BIKE,
                                        onClick = { viewModel.setRouteSpeedMode(SpeedMode.BIKE) },
                                        label = { Text("骑行") }
                                    )
                                    FilterChip(
                                        selected = uiState.routeLoopEnabled,
                                        onClick = { viewModel.setRouteLoopEnabled(!uiState.routeLoopEnabled) },
                                        label = { Text("循环") },
                                        leadingIcon = { Icon(Icons.Default.Repeat, contentDescription = null) }
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    IconButton(onClick = { importGpxLauncher.launch(arrayOf("*/*")) }) {
                                        Icon(Icons.Default.FileDownload, contentDescription = "导入 GPX")
                                    }
                                    IconButton(
                                        onClick = {
                                            if (uiState.routeWaypoints.size < 2) {
                                                Toast.makeText(context, "至少需要 2 个节点才能导出 GPX", Toast.LENGTH_SHORT).show()
                                            } else {
                                                exportGpxLauncher.launch("goanywhere_route.gpx")
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.FileUpload, contentDescription = "导出 GPX")
                                    }
                                    IconButton(
                                        onClick = {
                                            if (uiState.routeWaypoints.size < 2) {
                                                Toast.makeText(context, "至少需要 2 个节点才能保存路线", Toast.LENGTH_SHORT).show()
                                            } else {
                                                showSaveRouteDialog = true
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.BookmarkAdd, contentDescription = "保存为常用路线")
                                    }
                                    IconButton(onClick = { showSavedRoutesDialog = true }) {
                                        Icon(Icons.Default.Bookmarks, contentDescription = "常用路线")
                                    }
                                    Spacer(modifier = Modifier.weight(1f))
                                    if (mockState.isRouteRunning) {
                                        Button(onClick = viewModel::toggleRoutePause) {
                                            Text(if (mockState.isRoutePaused) "继续" else "暂停")
                                        }
                                        TextButton(onClick = { viewModel.stopMock(context) }) {
                                            Text("停止")
                                        }
                                    } else {
                                        Button(onClick = { viewModel.startRouteSimulation(context) }) {
                                            Text("开始路线")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // 长按逆地理编码信息卡片（含保存、复制、分享、一键传送）
                        uiState.selectedPoiCard?.let { poiCard ->
                            ElevatedCard(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(start = 16.dp, end = 88.dp, bottom = 20.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = poiCard.address,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = viewModel::dismissPoiCard) {
                                            Icon(Icons.Default.Close, contentDescription = "关闭")
                                        }
                                    }
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "BD09: %.6f, %.6f",
                                            poiCard.bd09.longitude,
                                            poiCard.bd09.latitude
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(onClick = viewModel::saveMarkedPoint) {
                                            Icon(Icons.Default.BookmarkBorder, contentDescription = "保存")
                                        }
                                        IconButton(onClick = {
                                            val coord = "${poiCard.bd09.longitude},${poiCard.bd09.latitude}"
                                            ShareHelper.copyToClipboard(context, "BD09", coord)
                                            Toast.makeText(context, R.string.app_location_copy, Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "复制")
                                        }
                                        IconButton(onClick = {
                                            val coord = "${poiCard.bd09.longitude},${poiCard.bd09.latitude}"
                                            ShareHelper.shareText(context, "分享位置", coord)
                                        }) {
                                            Icon(Icons.Default.Share, contentDescription = "分享")
                                        }
                                        IconButton(onClick = { viewModel.onPrimaryActionClick(context) }) {
                                            Icon(
                                                Icons.Default.FlightTakeoff,
                                                contentDescription = "一键传送",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 主启动 / 传送 / 停止按钮
                        FloatingActionButton(
                            onClick = { viewModel.onPrimaryActionClick(context) },
                            containerColor = if (mockState.isRunning && uiState.markedPoint == null) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 16.dp, bottom = 20.dp)
                        ) {
                            val icon = when {
                                mockState.isRunning && uiState.markedPoint == null -> Icons.Default.Stop
                                mockState.isRunning -> Icons.Default.FlightTakeoff
                                else -> Icons.Default.LocationOn
                            }
                            Icon(icon, contentDescription = "启动或停止模拟")
                        }
                    }
                }

                // 紧凑气泡式提示条：宽度随文本自适应，右侧留出 88dp 避免遮挡右下角悬浮按钮
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 88.dp, bottom = 24.dp)
                ) { data ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        shadowElevation = 4.dp,
                        modifier = Modifier.wrapContentWidth()
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }

    if (uiState.showCoordInputDialog) {
        CoordinateInputDialog(
            onDismiss = viewModel::dismissCoordInputDialog,
            onConfirm = viewModel::submitManualCoordinates
        )
    }

    when (activeDialog) {
        ActivePromptDialog.ENABLE_GPS -> {
            SystemPromptDialog(
                title = "启用定位服务",
                message = "是否开启 GPS 定位服务？",
                confirmLabel = "确定",
                onConfirm = {
                    activeDialog = ActivePromptDialog.NONE
                    runCatching { context.startActivity(SystemPermissionHelper.locationSettingsIntent()) }
                },
                onDismiss = { activeDialog = ActivePromptDialog.NONE }
            )
        }
        ActivePromptDialog.ENABLE_OVERLAY -> {
            SystemPromptDialog(
                title = "启用悬浮窗",
                message = "为了模拟定位的稳定性及使用摇杆，请开启「显示悬浮窗」权限。",
                confirmLabel = "去设置",
                onConfirm = {
                    activeDialog = ActivePromptDialog.NONE
                    runCatching { context.startActivity(SystemPermissionHelper.overlaySettingsIntent(context)) }
                },
                onDismiss = { activeDialog = ActivePromptDialog.NONE }
            )
        }
        ActivePromptDialog.ENABLE_MOCK -> {
            val devEnabled = SystemPermissionHelper.isDeveloperOptionsEnabled(context)
            if (devEnabled) {
                SystemPromptDialog(
                    title = "未选择模拟位置应用",
                    message = "按以下步骤开启：\n1. 点击下方「去开发者选项」\n2. 向下滚动找到「选择模拟位置信息应用」\n3. 选择「GoAnywhere」后返回即可使用",
                    confirmLabel = "去开发者选项",
                    onConfirm = {
                        activeDialog = ActivePromptDialog.NONE
                        runCatching { context.startActivity(SystemPermissionHelper.developerSettingsIntent()) }
                            .onFailure {
                                runCatching { context.startActivity(SystemPermissionHelper.systemSettingsIntent()) }
                            }
                    },
                    onDismiss = { activeDialog = ActivePromptDialog.NONE }
                )
            } else {
                SystemPromptDialog(
                    title = "请先开启开发者模式",
                    message = "系统尚未开启「开发者选项」，请按步骤操作：\n1. 点击下方「去关于手机」\n2. 连续点击「版本号 / 系统版本」7 次，直到提示已进入开发者模式\n3. 返回本应用再次点击启动，在开发者选项中选择「GoAnywhere」作为模拟位置信息应用",
                    confirmLabel = "去关于手机",
                    onConfirm = {
                        activeDialog = ActivePromptDialog.NONE
                        runCatching { context.startActivity(SystemPermissionHelper.deviceInfoSettingsIntent()) }
                            .onFailure {
                                runCatching { context.startActivity(SystemPermissionHelper.systemSettingsIntent()) }
                            }
                    },
                    onDismiss = { activeDialog = ActivePromptDialog.NONE }
                )
            }
        }
        ActivePromptDialog.NONE -> Unit
    }

    if (showTimerDialog) {
        val options = listOf(
            null to "关闭定时",
            15 to "15 分钟后自动停止",
            30 to "30 分钟后自动停止",
            60 to "60 分钟后自动停止",
            120 to "120 分钟后自动停止"
        )
        AlertDialog(
            onDismissRequest = { showTimerDialog = false },
            title = { Text("定时自动停止模拟") },
            text = {
                Column {
                    options.forEach { (minutes, label) ->
                        ListItem(
                            headlineContent = { Text(label) },
                            modifier = Modifier.clickable {
                                viewModel.setAutoStopTimer(minutes)
                                showTimerDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimerDialog = false }) { Text("关闭") }
            }
        )
    }

    if (showSaveRouteDialog) {
        var routeName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveRouteDialog = false },
            title = { Text("保存为常用路线") },
            text = {
                OutlinedTextField(
                    value = routeName,
                    onValueChange = { routeName = it },
                    label = { Text("路线名称") },
                    placeholder = { Text("例如：早跑环线") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveCurrentRoute(routeName)
                        showSaveRouteDialog = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveRouteDialog = false }) { Text("取消") }
            }
        )
    }

    if (showSavedRoutesDialog) {
        AlertDialog(
            onDismissRequest = { showSavedRoutesDialog = false },
            title = { Text("常用路线") },
            text = {
                if (savedRoutes.isEmpty()) {
                    Text("暂无已保存的路线，在地图上标点后可点击收藏按钮保存。")
                } else {
                    LazyColumn(modifier = Modifier.height(280.dp)) {
                        items(savedRoutes, key = { it.id }) { route ->
                            val distText = if (route.distanceMeters >= 1000.0) {
                                String.format(Locale.US, "%.2f km", route.distanceMeters / 1000.0)
                            } else {
                                String.format(Locale.US, "%.0f m", route.distanceMeters)
                            }
                            ListItem(
                                headlineContent = { Text(route.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text("${route.waypointCount} 个节点 · $distText") },
                                trailingContent = {
                                    IconButton(onClick = { viewModel.deleteSavedRoute(route.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "删除路线")
                                    }
                                },
                                modifier = Modifier.clickable {
                                    viewModel.loadSavedRoute(route)
                                    showSavedRoutesDialog = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSavedRoutesDialog = false }) { Text("关闭") }
            }
        )
    }
}

@Composable
private fun CoordinateInputDialog(
    onDismiss: () -> Unit,
    onConfirm: (lng: Double, lat: Double, isBd09: Boolean) -> Unit
) {
    var lngText by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var isBd09 by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("请输入经度和纬度") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = lngText,
                    onValueChange = { lngText = it; errorMessage = null },
                    label = { Text(stringResource(R.string.label_longitude)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it; errorMessage = null },
                    label = { Text(stringResource(R.string.label_latitude)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = isBd09, onClick = { isBd09 = true })
                    Text(stringResource(R.string.input_position_baidu))
                    Spacer(modifier = Modifier.width(12.dp))
                    RadioButton(selected = !isBd09, onClick = { isBd09 = false })
                    Text(stringResource(R.string.input_position_gps))
                }
                errorMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val lng = lngText.trim().toDoubleOrNull()
                    val lat = latText.trim().toDoubleOrNull()
                    when {
                        lng == null || lat == null -> errorMessage = "请输入合法的经纬度数字"
                        lng !in -180.0..180.0 -> errorMessage = "经度范围为 -180.0 ~ 180.0"
                        lat !in -90.0..90.0 -> errorMessage = "纬度范围为 -90.0 ~ 90.0"
                        else -> onConfirm(lng, lat, isBd09)
                    }
                }
            ) { Text(stringResource(R.string.input_position_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.input_position_cancel)) }
        }
    )
}

@Composable
private fun SystemPromptDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
