package com.wei.goanywhere

import android.app.Application
import com.baidu.location.LocationClient
import com.baidu.mapapi.CoordType
import com.baidu.mapapi.SDKInitializer
import com.wei.goanywhere.core.util.AppLogger
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class GoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)

        // 百度地图 & 定位 SDK 隐私合规与 AK 初始化
        SDKInitializer.setAgreePrivacy(this, true)
        LocationClient.setAgreePrivacy(true)
        LocationClient.setKey(BuildConfig.MAPS_API_KEY)
        SDKInitializer.setApiKey(BuildConfig.MAPS_API_KEY)
        SDKInitializer.initialize(this)
        SDKInitializer.setCoordType(CoordType.BD09LL)
    }
}
