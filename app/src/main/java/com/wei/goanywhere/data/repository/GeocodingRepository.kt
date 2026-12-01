package com.wei.goanywhere.data.repository

import com.baidu.mapapi.model.LatLng
import com.baidu.mapapi.search.core.SearchResult
import com.baidu.mapapi.search.geocode.GeoCodeResult
import com.baidu.mapapi.search.geocode.GeoCoder
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult
import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class GeocodingRepository @Inject constructor() {

    suspend fun resolveAddress(bd09: Bd09Point, fallbackName: String? = null): String {
        val defaultName = fallbackName?.takeIf { it.isNotBlank() } ?: "位置"
        val resolved = withTimeoutOrNull(5_000L) {
            reverseGeocodeWithBaiduSdk(bd09)
        }
        return resolved?.takeIf { it.isNotBlank() } ?: defaultName
    }

    private suspend fun reverseGeocodeWithBaiduSdk(bd09: Bd09Point): String? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val geoCoder = runCatching { GeoCoder.newInstance() }.getOrNull()
                if (geoCoder == null) {
                    if (cont.isActive) cont.resume(null)
                    return@suspendCancellableCoroutine
                }

                val cleanup = {
                    runCatching {
                        geoCoder.setOnGetGeoCodeResultListener(null)
                        geoCoder.destroy()
                    }
                }

                geoCoder.setOnGetGeoCodeResultListener(object : OnGetGeoCoderResultListener {
                    override fun onGetGeoCodeResult(result: GeoCodeResult?) = Unit

                    override fun onGetReverseGeoCodeResult(result: ReverseGeoCodeResult?) {
                        val address = if (result != null && result.error == SearchResult.ERRORNO.NO_ERROR) {
                            result.address?.takeIf { it.isNotBlank() }
                                ?: result.sematicDescription?.takeIf { it.isNotBlank() }
                        } else {
                            AppLogger.i("Baidu SDK reverseGeocode failed: ${result?.error}")
                            null
                        }
                        cleanup()
                        if (cont.isActive) cont.resume(address)
                    }
                })

                cont.invokeOnCancellation { cleanup() }

                val started = runCatching {
                    geoCoder.reverseGeoCode(
                        ReverseGeoCodeOption().location(LatLng(bd09.latitude, bd09.longitude))
                    )
                }.getOrDefault(false)

                if (!started) {
                    cleanup()
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
}
