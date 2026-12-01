package com.wei.goanywhere.core.model

data class Wgs84Point(
    val longitude: Double,
    val latitude: Double
)

data class Bd09Point(
    val longitude: Double,
    val latitude: Double
)

data class LocationPoint(
    val name: String,
    val address: String = "",
    val wgs84: Wgs84Point,
    val bd09: Bd09Point,
    val altitude: Double = DEFAULT_ALTITUDE
) {
    companion object {
        const val DEFAULT_ALTITUDE = 55.0
        val DEFAULT_BD09 = Bd09Point(longitude = 117.07018449827267, latitude = 36.547743718042415)
        val DEFAULT_WGS84 = Wgs84Point(longitude = 117.027707, latitude = 36.667662)
    }
}

data class PoiSuggestion(
    val name: String,
    val address: String,
    val bd09: Bd09Point
)
