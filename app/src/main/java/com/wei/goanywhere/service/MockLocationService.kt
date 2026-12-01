package com.wei.goanywhere.service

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
import com.wei.goanywhere.MainActivity
import com.wei.goanywhere.R
import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.util.AppLogger
import com.wei.goanywhere.core.util.NaturalLocationRandomizer
import com.wei.goanywhere.data.repository.LocationHistoryRepository
import com.wei.goanywhere.data.repository.SettingsRepository
import com.wei.goanywhere.joystick.FloatingJoystickManager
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
    private val driftGenerator = NaturalLocationRandomizer.LiveDriftGenerator()

    @Volatile
    private var currentSettings: AppSettings = AppSettings()

    private val notificationActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_SHOW_JOYSTICK -> mockController.setJoystickVisible(true)
                ACTION_HIDE_JOYSTICK -> mockController.setJoystickVisible(false)
                ACTION_STOP_MOCK -> stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager

        registerNotificationReceiver()
        startForegroundNotification()
        setupTestProviders()
        observeSettings()
        startMockLocationLoop()

        joystickManager = FloatingJoystickManager(
            context = this,
            scope = lifecycleScope,
            mockController = mockController,
            settingsRepository = settingsRepository,
            locationHistoryRepository = locationHistoryRepository
        )
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_NOT_STICKY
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
            addAction(ACTION_STOP_MOCK)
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
        val stopIntent = PendingIntent.getBroadcast(
            this,
            4,
            Intent(ACTION_STOP_MOCK).setPackage(packageName),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.app_service_tips))
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.note_show), showIntent)
            .addAction(0, getString(R.string.note_hide), hideIntent)
            .addAction(0, "停止", stopIntent)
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
            var lastTickElapsed = SystemClock.elapsedRealtime()
            while (isActive) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val deltaMs = (nowElapsed - lastTickElapsed).coerceIn(0L, 1000L)
                lastTickElapsed = nowElapsed

                val settings = currentSettings
                val preSnapshot = mockController.state.value
                if (preSnapshot.isRouteRunning && !preSnapshot.isRoutePaused) {
                    val baseSpeed = settings.speedFor(preSnapshot.routeSpeedMode)
                    mockController.advanceRouteStep(deltaMs, baseSpeed)
                }

                val snapshot = mockController.state.value
                val delayMs = if (settings.liveDriftEnabled) {
                    val sample = driftGenerator.nextSample(snapshot.currentWgs84, snapshot.altitude)
                    pushAllProviders(
                        latitude = sample.point.latitude,
                        longitude = sample.point.longitude,
                        altitude = sample.altitude,
                        bearing = snapshot.bearing,
                        speed = snapshot.speedMetersPerSec.toFloat(),
                        gpsAccuracy = sample.gpsAccuracy,
                        networkAccuracy = sample.networkAccuracy,
                        satellites = sample.satellites
                    )
                    sample.nextDelayMillis
                } else {
                    pushAllProviders(
                        latitude = snapshot.currentWgs84.latitude,
                        longitude = snapshot.currentWgs84.longitude,
                        altitude = snapshot.altitude,
                        bearing = snapshot.bearing,
                        speed = snapshot.speedMetersPerSec.toFloat(),
                        gpsAccuracy = 3f,
                        networkAccuracy = 10f,
                        satellites = 7
                    )
                    100L
                }
                delay(delayMs)
            }
        }
    }

    private fun pushAllProviders(
        latitude: Double,
        longitude: Double,
        altitude: Double,
        bearing: Float,
        speed: Float,
        gpsAccuracy: Float,
        networkAccuracy: Float,
        satellites: Int
    ) {
        pushMockLocation(
            provider = LocationManager.NETWORK_PROVIDER,
            latitude = latitude,
            longitude = longitude,
            altitude = altitude,
            bearing = bearing,
            speed = speed,
            accuracy = networkAccuracy,
            satellites = satellites
        )
        pushMockLocation(
            provider = LocationManager.GPS_PROVIDER,
            latitude = latitude,
            longitude = longitude,
            altitude = altitude,
            bearing = bearing,
            speed = speed,
            accuracy = gpsAccuracy,
            satellites = satellites
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            pushMockLocation(
                provider = LocationManager.FUSED_PROVIDER,
                latitude = latitude,
                longitude = longitude,
                altitude = altitude,
                bearing = bearing,
                speed = speed,
                accuracy = gpsAccuracy,
                satellites = satellites
            )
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
                // API 27-30 兼容常量：POWER_HIGH = 3, POWER_LOW = 1, ACCURACY_FINE = 1, ACCURACY_COARSE = 2
                locationManager.addTestProvider(
                    provider,
                    requiresNetwork,
                    requiresSatellite,
                    requiresNetwork,
                    requiresNetwork,
                    true,
                    true,
                    true,
                    if (accuracyFine) LEGACY_POWER_HIGH else LEGACY_POWER_LOW,
                    if (accuracyFine) LEGACY_ACCURACY_FINE else LEGACY_ACCURACY_COARSE
                )
            }
            locationManager.setTestProviderEnabled(provider, true)
        }.onFailure {
            AppLogger.e("Failed to register test provider: $provider", it)
        }
    }

    private fun pushMockLocation(
        provider: String,
        latitude: Double,
        longitude: Double,
        altitude: Double,
        bearing: Float,
        speed: Float,
        accuracy: Float,
        satellites: Int
    ) {
        runCatching {
            val location = Location(provider).apply {
                this.latitude = latitude
                this.longitude = longitude
                this.altitude = altitude
                this.bearing = bearing
                this.speed = speed
                this.accuracy = accuracy
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                extras = Bundle().apply { putInt("satellites", satellites) }
            }
            locationManager.setTestProviderLocation(provider, location)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "SERVICE_GO_NOTE"
        private const val ACTION_SHOW_JOYSTICK = "com.wei.goanywhere.ACTION_SHOW_JOYSTICK"
        private const val ACTION_HIDE_JOYSTICK = "com.wei.goanywhere.ACTION_HIDE_JOYSTICK"
        private const val ACTION_STOP_MOCK = "com.wei.goanywhere.ACTION_STOP_MOCK"
        private const val LEGACY_POWER_LOW = 1
        private const val LEGACY_POWER_HIGH = 3
        private const val LEGACY_ACCURACY_FINE = 1
        private const val LEGACY_ACCURACY_COARSE = 2
    }
}
