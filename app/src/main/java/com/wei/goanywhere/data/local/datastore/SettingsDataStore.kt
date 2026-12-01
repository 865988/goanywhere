package com.wei.goanywhere.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import com.wei.goanywhere.core.model.AppSettings
import com.wei.goanywhere.core.model.JoystickStyle
import com.wei.goanywhere.core.util.AppLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val SHOW_JOYSTICK = booleanPreferencesKey("show_joystick")
        val JOYSTICK_STYLE = intPreferencesKey("joystick_style")
        val JOYSTICK_ALPHA = floatPreferencesKey("joystick_alpha")
        val JOYSTICK_POS_X = intPreferencesKey("joystick_pos_x")
        val JOYSTICK_POS_Y = intPreferencesKey("joystick_pos_y")
        val WALK_SPEED = doublePreferencesKey("walk_speed")
        val RUN_SPEED = doublePreferencesKey("run_speed")
        val BIKE_SPEED = doublePreferencesKey("bike_speed")
        val ALTITUDE = doublePreferencesKey("altitude")
        val RANDOM_OFFSET_ENABLED = booleanPreferencesKey("random_offset_enabled")
        val LIVE_DRIFT_ENABLED = booleanPreferencesKey("live_drift_enabled")
        val MAX_LON_OFFSET = doublePreferencesKey("max_lon_offset")
        val MAX_LAT_OFFSET = doublePreferencesKey("max_lat_offset")
        val LOG_DISABLED = booleanPreferencesKey("log_disabled")
        val HISTORY_EXPIRATION_DAYS = intPreferencesKey("history_expiration_days")
        val AGREEMENT_ACCEPTED = booleanPreferencesKey("agreement_accepted")
    }

    val settingsFlow: Flow<AppSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                AppLogger.e("DataStore read error", exception)
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val logDisabled = prefs[Keys.LOG_DISABLED] ?: false
            AppLogger.isDisabled = logDisabled
            AppSettings(
                showJoystick = prefs[Keys.SHOW_JOYSTICK] ?: true,
                joystickStyle = JoystickStyle.fromValue(prefs[Keys.JOYSTICK_STYLE] ?: 0),
                joystickAlpha = (prefs[Keys.JOYSTICK_ALPHA] ?: 1.0f).coerceIn(0.3f, 1.0f),
                joystickPosX = prefs[Keys.JOYSTICK_POS_X] ?: 240,
                joystickPosY = prefs[Keys.JOYSTICK_POS_Y] ?: 240,
                walkSpeed = prefs[Keys.WALK_SPEED] ?: 1.2,
                runSpeed = prefs[Keys.RUN_SPEED] ?: 3.6,
                bikeSpeed = prefs[Keys.BIKE_SPEED] ?: 10.0,
                altitude = prefs[Keys.ALTITUDE] ?: 55.0,
                randomOffsetEnabled = prefs[Keys.RANDOM_OFFSET_ENABLED] ?: false,
                liveDriftEnabled = prefs[Keys.LIVE_DRIFT_ENABLED] ?: true,
                maxLonOffsetMeters = prefs[Keys.MAX_LON_OFFSET] ?: 10.0,
                maxLatOffsetMeters = prefs[Keys.MAX_LAT_OFFSET] ?: 10.0,
                logDisabled = logDisabled,
                historyExpirationDays = prefs[Keys.HISTORY_EXPIRATION_DAYS] ?: 7,
                agreementAccepted = prefs[Keys.AGREEMENT_ACCEPTED] ?: false
            )
        }

    suspend fun setShowJoystick(show: Boolean) {
        dataStore.edit { it[Keys.SHOW_JOYSTICK] = show }
    }

    suspend fun setJoystickStyle(style: JoystickStyle) {
        dataStore.edit { it[Keys.JOYSTICK_STYLE] = style.value }
    }

    suspend fun setJoystickAlpha(alpha: Float) {
        dataStore.edit { it[Keys.JOYSTICK_ALPHA] = alpha.coerceIn(0.3f, 1.0f) }
    }

    suspend fun setJoystickPosition(x: Int, y: Int) {
        dataStore.edit {
            it[Keys.JOYSTICK_POS_X] = x
            it[Keys.JOYSTICK_POS_Y] = y
        }
    }

    suspend fun setWalkSpeed(speed: Double) {
        dataStore.edit { it[Keys.WALK_SPEED] = speed }
    }

    suspend fun setRunSpeed(speed: Double) {
        dataStore.edit { it[Keys.RUN_SPEED] = speed }
    }

    suspend fun setBikeSpeed(speed: Double) {
        dataStore.edit { it[Keys.BIKE_SPEED] = speed }
    }

    suspend fun setAltitude(altitude: Double) {
        dataStore.edit { it[Keys.ALTITUDE] = altitude }
    }

    suspend fun setRandomOffsetEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.RANDOM_OFFSET_ENABLED] = enabled }
    }

    suspend fun setLiveDriftEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.LIVE_DRIFT_ENABLED] = enabled }
    }

    suspend fun setMaxLonOffsetMeters(meters: Double) {
        dataStore.edit { it[Keys.MAX_LON_OFFSET] = meters }
    }

    suspend fun setMaxLatOffsetMeters(meters: Double) {
        dataStore.edit { it[Keys.MAX_LAT_OFFSET] = meters }
    }

    suspend fun setLogDisabled(disabled: Boolean) {
        AppLogger.isDisabled = disabled
        dataStore.edit { it[Keys.LOG_DISABLED] = disabled }
    }

    suspend fun setHistoryExpirationDays(days: Int) {
        dataStore.edit { it[Keys.HISTORY_EXPIRATION_DAYS] = days }
    }

    suspend fun setAgreementAccepted(accepted: Boolean) {
        dataStore.edit { it[Keys.AGREEMENT_ACCEPTED] = accepted }
    }
}
