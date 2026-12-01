package com.wei.goanywhere.data.repository

import com.wei.goanywhere.BuildConfig
import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.util.AppLogger
import com.wei.goanywhere.data.remote.BaiduGeocodingApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeocodingRepository @Inject constructor(
    private val api: BaiduGeocodingApi
) {
    suspend fun resolveAddress(bd09: Bd09Point, fallbackName: String? = null): String {
        return try {
            val response = api.reverseGeocode(
                ak = BuildConfig.MAPS_API_KEY,
                location = "${bd09.latitude},${bd09.longitude}",
                mcode = BuildConfig.MAPS_SAFE_CODE
            )
            if (response.status == 0 && !response.result?.formattedAddress.isNullOrBlank()) {
                response.result!!.formattedAddress
            } else {
                fallbackName?.takeIf { it.isNotBlank() }
                    ?: response.message?.takeIf { it.isNotBlank() }
                    ?: "地图位置"
            }
        } catch (e: Exception) {
            AppLogger.e("Reverse geocoding failed", e)
            fallbackName?.takeIf { it.isNotBlank() } ?: "地图位置"
        }
    }
}
