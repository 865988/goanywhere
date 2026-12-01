package com.wei.goanywhere.data.sensor

import android.content.Context
import com.baidu.location.BDAbstractLocationListener
import com.baidu.location.BDLocation
import com.baidu.location.LocationClient
import com.baidu.location.LocationClientOption
import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.util.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

data class RealLocationUpdate(
    val bd09: Bd09Point,
    val radius: Float,
    val city: String?
)

@Singleton
class BaiduLocationClientFlow @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun observeLocation(): Flow<RealLocationUpdate> = callbackFlow {
        val client = try {
            LocationClient(context)
        } catch (e: Exception) {
            AppLogger.e("Failed to create Baidu LocationClient", e)
            close(e)
            return@callbackFlow
        }

        val listener = object : BDAbstractLocationListener() {
            override fun onReceiveLocation(bdLocation: BDLocation?) {
                if (bdLocation == null) return
                val err = bdLocation.locType
                if (err == BDLocation.TypeCriteriaException || err == BDLocation.TypeNetWorkException) {
                    client.requestLocation()
                    return
                }
                if (bdLocation.latitude == 4.9E-324 || bdLocation.longitude == 4.9E-324) {
                    return
                }
                trySend(
                    RealLocationUpdate(
                        bd09 = Bd09Point(
                            longitude = bdLocation.longitude,
                            latitude = bdLocation.latitude
                        ),
                        radius = bdLocation.radius,
                        city = bdLocation.city
                    )
                )
            }

            override fun onLocDiagnosticMessage(
                locType: Int,
                diagnosticType: Int,
                diagnosticMessage: String?
            ) {
                AppLogger.i("Baidu Loc Diagnostic: $locType-$diagnosticType-$diagnosticMessage")
            }
        }

        client.registerLocationListener(listener)
        client.locOption = LocationClientOption().apply {
            locationMode = LocationClientOption.LocationMode.Hight_Accuracy
            coorType = "bd09ll"
            scanSpan = 1000
            setIsNeedAddress(true)
            setNeedDeviceDirect(false)
            isLocationNotify = true
            setIgnoreKillProcess(true)
            setIsNeedLocationDescribe(false)
            setIsNeedLocationPoiList(false)
            SetIgnoreCacheException(true)
            isOpenGnss = true
            setIsNeedAltitude(false)
        }
        client.start()

        awaitClose {
            runCatching {
                client.unRegisterLocationListener(listener)
                client.stop()
            }
        }
    }
}
