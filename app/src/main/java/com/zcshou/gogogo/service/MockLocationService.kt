package com.zcshou.gogogo.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.zcshou.gogogo.MainActivity
import com.zcshou.gogogo.R
import com.zcshou.gogogo.core.model.MockServiceState
import com.zcshou.gogogo.core.util.AppLogger
import com.zcshou.gogogo.data.repository.LocationHistoryRepository
import com.zcshou.gogogo.data.repository.SettingsRepository
import com.zcshou.gogogo.joystick.FloatingJoystickManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MockLocationService : LifecycleService() {

    @Inject lateinit var mockController: MockController
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var locationHistoryRepository: LocationHistoryRepository

    private lateinit var locationManager: LocationManager
    private var joystickManager: FloatingJoystickManager? = null
    private val notificationActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_SHOW_JOYSTICK -> mockController.setJoystickVisible(true)
                ACTION_HIDE_JOYSTICK -> mockController.setJoystickVisible(false)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        registerNotificationReceiver()
        startForegroundNotification()
        setupTestProviders()
        startMockLocationLoop()

        joystickManager = FloatingJoystickManager(
            context = this,
            scope = lifecycleScope,
            mockController = mockController,
            settingsRepository = settingsRepository,
            locationHistoryRepository = locationHistoryRepository
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        joystickManager?.destroy()
        joystickManager = null
        removeTestProviders()
        runCatching { unregisterReceiver(notificationActionReceiver) }
        mockController.markStopped()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private fun registerNotificationReceiver() {
        val filter = IntentFilter().apply {
            addAction(ACTION_SHOW_JOYSTICK)
            addAction(ACTION_HIDE_JOYSTICK)
        }
        ContextCompat.registerReceiver(
            this,
            notificationActionReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun startForegroundNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.app_name),
            NotificationManager.IMPORTANCE_LOW
        )
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(channel)

        val contentIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = PendingIntent.getBroadcast(
            this,
            2,
            Intent(ACTION_SHOW_JOYSTICK).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE
        )
        val hideIntent = PendingIntent.getBroadcast(
            this,
            3,
            Intent(ACTION_HIDE_JOYSTICK).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.app_service_tips))
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.note_show), showIntent)
            .addAction(0, getString(R.string.note_hide), hideIntent)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundServiceType)
    }

    private fun startMockLocationLoop() {
        lifecycleScope.launch(Dispatchers.Default) {
            while (isActive) {
                val snapshot = mockController.state.value
                pushMockLocation(LocationManager.NETWORK_PROVIDER, snapshot, accuracy = 10f)
                pushMockLocation(LocationManager.GPS_PROVIDER, snapshot, accuracy = 3f)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    pushMockLocation(LocationManager.FUSED_PROVIDER, snapshot, accuracy = 3f)
                }
                delay(100L)
            }
        }
    }

    private fun setupTestProviders() {
        removeTestProviders()
        addProvider(LocationManager.NETWORK_PROVIDER, requiresNetwork = true, requiresSatellite = false, accuracyFine = false)
        addProvider(LocationManager.GPS_PROVIDER, requiresNetwork = false, requiresSatellite = true, accuracyFine = true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            addProvider(LocationManager.FUSED_PROVIDER, requiresNetwork = false, requiresSatellite = false, accuracyFine = true)
        }
    }

    private fun removeTestProviders() {
        val providers = buildList {
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
        }
        providers.forEach { provider ->
            runCatching {
                locationManager.setTestProviderEnabled(provider, false)
                locationManager.removeTestProvider(provider)
            }
        }
    }

    @SuppressLint("WrongConstant")
    private fun addProvider(
        provider: String,
        requiresNetwork: Boolean,
        requiresSatellite: Boolean,
        accuracyFine: Boolean
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                locationManager.addTestProvider(
                    provider,
                    requiresNetwork,
                    requiresSatellite,
                    requiresNetwork,
                    requiresNetwork,
                    true,
                    true,
                    true,
                    if (accuracyFine) ProviderProperties.POWER_USAGE_HIGH else ProviderProperties.POWER_USAGE_LOW,
                    if (accuracyFine) ProviderProperties.ACCURACY_FINE else ProviderProperties.ACCURACY_COARSE
                )
            } else {
                @Suppress("DEPRECATION")
                locationManager.addTestProvider(
                    provider,
                    requiresNetwork,
                    requiresSatellite,
                    requiresNetwork,
                    requiresNetwork,
                    true,
                    true,
                    true,
                    if (accuracyFine) Criteria.POWER_HIGH else Criteria.POWER_LOW,
                    if (accuracyFine) Criteria.ACCURACY_FINE else Criteria.ACCURACY_COARSE
                )
            }
            locationManager.setTestProviderEnabled(provider, true)
        }.onFailure {
            AppLogger.e("Failed to register test provider: $provider", it)
        }
    }

    private fun pushMockLocation(provider: String, state: MockServiceState, accuracy: Float) {
        runCatching {
            val location = Location(provider).apply {
                latitude = state.currentWgs84.latitude
                longitude = state.currentWgs84.longitude
                altitude = state.altitude
                bearing = state.bearing
                speed = state.speedMetersPerSec.toFloat()
                this.accuracy = accuracy
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                extras = Bundle().apply { putInt("satellites", 7) }
            }
            locationManager.setTestProviderLocation(provider, location)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "SERVICE_GO_NOTE"
        private const val ACTION_SHOW_JOYSTICK = "com.zcshou.gogogo.ACTION_SHOW_JOYSTICK"
        private const val ACTION_HIDE_JOYSTICK = "com.zcshou.gogogo.ACTION_HIDE_JOYSTICK"
    }
}
