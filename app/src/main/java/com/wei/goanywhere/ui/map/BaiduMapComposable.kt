package com.wei.goanywhere.ui.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.baidu.mapapi.map.BaiduMap
import com.baidu.mapapi.map.BitmapDescriptorFactory
import com.baidu.mapapi.map.MapPoi
import com.baidu.mapapi.map.MapStatus
import com.baidu.mapapi.map.MapStatusUpdateFactory
import com.baidu.mapapi.map.MapView
import com.baidu.mapapi.map.MarkerOptions
import com.baidu.mapapi.map.MyLocationConfiguration
import com.baidu.mapapi.map.MyLocationData
import com.baidu.mapapi.model.LatLng
import com.wei.goanywhere.R
import com.wei.goanywhere.core.model.Bd09Point
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun BaiduMapComposable(
    layerType: MapLayerType,
    realLocation: Bd09Point?,
    locationRadius: Float,
    compassAzimuth: Float,
    markedPoint: Bd09Point?,
    cameraCommands: SharedFlow<MapCameraCommand>,
    onMapClick: (Bd09Point, String?) -> Unit,
    onMapLongClick: (Bd09Point) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMapClick by rememberUpdatedState(onMapClick)
    val latestOnMapLongClick by rememberUpdatedState(onMapLongClick)

    val markerIcon = remember { BitmapDescriptorFactory.fromResource(R.drawable.icon_gcoding) }
    val mapView = remember {
        MapView(context).apply {
            showZoomControls(false)
            map.isMyLocationEnabled = true
            map.setMyLocationConfiguration(
                MyLocationConfiguration(MyLocationConfiguration.LocationMode.NORMAL, true, null)
            )
            map.setOnMapClickListener(object : BaiduMap.OnMapClickListener {
                override fun onMapClick(point: LatLng) {
                    latestOnMapClick(Bd09Point(point.longitude, point.latitude), null)
                }

                override fun onMapPoiClick(poi: MapPoi) {
                    latestOnMapClick(
                        Bd09Point(poi.position.longitude, poi.position.latitude),
                        poi.name
                    )
                }
            })
            map.setOnMapLongClickListener { point ->
                latestOnMapLongClick(Bd09Point(point.longitude, point.latitude))
            }
            map.setOnMapDoubleClickListener {
                map.animateMapStatus(MapStatusUpdateFactory.zoomIn())
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                mapView.map.isMyLocationEnabled = false
                mapView.onDestroy()
                markerIcon.recycle()
            }
        }
    }

    LaunchedEffect(cameraCommands, mapView) {
        cameraCommands.collect { command ->
            val baiduMap = mapView.map
            when (command) {
                is MapCameraCommand.MoveTo -> {
                    val target = LatLng(command.point.latitude, command.point.longitude)
                    val update = if (command.zoom != null) {
                        MapStatusUpdateFactory.newMapStatus(
                            MapStatus.Builder().target(target).zoom(command.zoom).build()
                        )
                    } else {
                        MapStatusUpdateFactory.newLatLng(target)
                    }
                    baiduMap.animateMapStatus(update)
                }
                MapCameraCommand.ZoomIn -> baiduMap.animateMapStatus(MapStatusUpdateFactory.zoomIn())
                MapCameraCommand.ZoomOut -> baiduMap.animateMapStatus(MapStatusUpdateFactory.zoomOut())
            }
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
        update = { view ->
            val baiduMap = view.map
            baiduMap.mapType = when (layerType) {
                MapLayerType.NORMAL -> BaiduMap.MAP_TYPE_NORMAL
                MapLayerType.SATELLITE -> BaiduMap.MAP_TYPE_SATELLITE
            }

            realLocation?.let { loc ->
                val locData = MyLocationData.Builder()
                    .accuracy(locationRadius)
                    .direction(compassAzimuth)
                    .latitude(loc.latitude)
                    .longitude(loc.longitude)
                    .build()
                baiduMap.setMyLocationData(locData)
            }

            baiduMap.clear()
            markedPoint?.let { pt ->
                baiduMap.addOverlay(
                    MarkerOptions()
                        .position(LatLng(pt.latitude, pt.longitude))
                        .icon(markerIcon)
                )
            }
        }
    )
}
