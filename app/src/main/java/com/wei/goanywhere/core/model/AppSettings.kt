package com.wei.goanywhere.core.model

enum class JoystickStyle(val value: Int) {
    ROCKER(0),
    BUTTON(1);

    companion object {
        fun fromValue(value: Int): JoystickStyle =
            entries.firstOrNull { it.value == value } ?: ROCKER
    }
}

enum class SpeedMode {
    WALK,
    RUN,
    BIKE
}

data class AppSettings(
    val showJoystick: Boolean = true,
    val joystickStyle: JoystickStyle = JoystickStyle.ROCKER,
    val joystickAlpha: Float = 1.0f,
    val joystickPosX: Int = 240,
    val joystickPosY: Int = 240,
    val walkSpeed: Double = 1.2,
    val runSpeed: Double = 3.6,
    val bikeSpeed: Double = 10.0,
    val altitude: Double = 55.0,
    val randomOffsetEnabled: Boolean = false,
    val liveDriftEnabled: Boolean = true,
    val maxLonOffsetMeters: Double = 10.0,
    val maxLatOffsetMeters: Double = 10.0,
    val logDisabled: Boolean = false,
    val historyExpirationDays: Int = 7,
    val agreementAccepted: Boolean = false
) {
    fun speedFor(mode: SpeedMode): Double = when (mode) {
        SpeedMode.WALK -> walkSpeed
        SpeedMode.RUN -> runSpeed
        SpeedMode.BIKE -> bikeSpeed
    }
}
