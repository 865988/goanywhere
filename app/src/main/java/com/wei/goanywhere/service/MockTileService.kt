package com.wei.goanywhere.service

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.wei.goanywhere.MainActivity
import com.wei.goanywhere.core.util.SystemPermissionHelper
import com.wei.goanywhere.data.repository.SettingsRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MockTileService : TileService() {

    @Inject lateinit var mockController: MockController
    @Inject lateinit var settingsRepository: SettingsRepository

    private var tileScope: CoroutineScope? = null

    override fun onStartListening() {
        super.onStartListening()
        tileScope?.cancel()
        tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).apply {
            launch {
                mockController.state.collect { state ->
                    updateTile(state.isRunning)
                }
            }
        }
    }

    override fun onStopListening() {
        tileScope?.cancel()
        tileScope = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val state = mockController.state.value
        if (state.isRunning) {
            mockController.stopMock(applicationContext)
            updateTile(false)
            return
        }

        val canStartDirectly = SystemPermissionHelper.isGpsOpened(this) &&
            SystemPermissionHelper.isAllowMockLocation(this)

        if (!canStartDirectly) {
            openMainActivity()
            return
        }

        val scope = tileScope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            val settings = runCatching { settingsRepository.settingsFlow.first() }.getOrNull()
            if (settings != null && settings.showJoystick && !SystemPermissionHelper.canDrawOverlays(this@MockTileService)) {
                openMainActivity()
                return@launch
            }
            mockController.startMock(
                context = applicationContext,
                target = state.currentWgs84,
                altitude = settings?.altitude ?: state.altitude,
                showJoystick = settings?.showJoystick ?: true
            )
            updateTile(true)
        }
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        startActivityAndCollapse(pendingIntent)
    }

    private fun updateTile(isRunning: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = if (isRunning) "模拟中" else "未运行"
        tile.updateTile()
    }
}
