
package com.example.inspectionlab4

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.view.ViewGroup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView

import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.CoordinateConverter
import com.amap.api.maps.MapsInitializer
import com.amap.api.maps.TextureMapView
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions

import java.text.DateFormat
import java.util.Date

private val RouteInk = Color(0xFF172B3A)
private val RouteLime = Color(0xFFD5F36A)


// ============================================================
// 实时巡检轨迹页面
// ============================================================

@Composable
fun LocationTrackingScreen(
    inspectorName: String,
    onBack: () -> Unit,
    onSaveRoute: (RouteRecord) -> Unit
) {
    val context = LocalContext.current

    val locationManager = remember {
        context.getSystemService(
            Context.LOCATION_SERVICE
        ) as LocationManager
    }

    val points = remember {
        mutableStateListOf<TrackPoint>()
    }

    var tracking by remember {
        mutableStateOf(false)
    }

    var startedAt by remember {
        mutableLongStateOf(0L)
    }

    var distanceMeters by remember {
        mutableFloatStateOf(0f)
    }

    var message by remember {
        mutableStateOf(
            "定位尚未启动。开始前请允许应用访问位置信息。"
        )
    }

    var activeListener by remember {
        mutableStateOf<LocationListener?>(null)
    }

    // 定位权限申请
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->

            message = if (results.values.any { it }) {
                "权限已更新，请再次点击开始记录。"
            } else {
                "未获得定位权限，无法采集轨迹。"
            }
        }

    fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
    }

    // 停止定位
    fun stopUpdates() {
        activeListener?.let { listener ->
            try {
                locationManager.removeUpdates(listener)
            } catch (_: SecurityException) {
            }
        }

        activeListener = null
        tracking = false
    }

    // 开始定位
    fun startUpdates() {

        if (!hasLocationPermission()) {

            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )

            message = "请在系统弹窗中授予定位权限。"
            return
        }

        if (tracking) return

        val provider = try {

            when {

                locationManager.isProviderEnabled(
                    LocationManager.GPS_PROVIDER
                ) -> LocationManager.GPS_PROVIDER

                locationManager.isProviderEnabled(
                    LocationManager.NETWORK_PROVIDER
                ) -> LocationManager.NETWORK_PROVIDER

                else -> null
            }

        } catch (_: Exception) {
            null
        }

        if (provider == null) {
            message = "系统定位服务未开启，请打开 GPS 或网络定位。"
            return
        }

        points.clear()
        distanceMeters = 0f
        startedAt = System.currentTimeMillis()

        val listener = object : LocationListener {

            override fun onLocationChanged(location: Location) {

                val next = TrackPoint(
                    location.latitude,
                    location.longitude,
                    location.time
                )

                val previous = points.lastOrNull()

                if (previous == null) {

                    points.add(next)

                } else {

                    val previousLocation = Location("previous").apply {
                        latitude = previous.latitude
                        longitude = previous.longitude
                    }

                    val moved = previousLocation.distanceTo(location)

                    if (moved >= 1.0f) {

                        distanceMeters += moved
                        points.add(next)
                    }
                }

                message = "正在记录 · ${points.size} 个定位点"
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(
                provider: String?,
                status: Int,
                extras: Bundle?
            ) = Unit

            override fun onProviderEnabled(provider: String) {
                message = "定位源已启用：$provider"
            }

            override fun onProviderDisabled(provider: String) {
                message = "定位源暂不可用：$provider"
            }
        }

        try {

            locationManager.requestLocationUpdates(
                provider,
                2000L,
                1f,
                listener,
                Looper.getMainLooper()
            )

            activeListener = listener
            tracking = true

            message = "已开始连续定位，请保持页面开启。"

            val lastKnown =
                locationManager.getLastKnownLocation(provider)

            val lastKnownAgeMillis = lastKnown?.elapsedRealtimeNanos?.let { timestampNanos ->
                val ageMillis =
                    (SystemClock.elapsedRealtimeNanos() - timestampNanos) / 1_000_000L
                if (ageMillis in 0..15_000L) ageMillis else null
            }
            if (lastKnown != null && lastKnownAgeMillis != null) {
                listener.onLocationChanged(lastKnown)
            }

        } catch (error: SecurityException) {

            message = "定位权限不足：${error.message ?: "请检查系统设置"}"

        } catch (error: Exception) {

            message = "启动定位失败：${error.message ?: "未知错误"}"
        }
    }

    // 页面退出时停止定位
    DisposableEffect(Unit) {
        onDispose {
            stopUpdates()
        }
    }

    // 页面布局
    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F0))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),

        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Column {
                Text(
                    "MOVEMENT / GPS",
                    color = Color(0xFF617380),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "巡检轨迹",
                    color = RouteInk,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black
                )
            }

            TextButton(onClick = onBack) {
                Text("返回")
            }
        }

        // 状态卡片
        Card(
            colors = CardDefaults.cardColors(
                containerColor = RouteInk
            ),
            shape = RoundedCornerShape(22.dp)
        ) {

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(18.dp),

                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Text(
                    "现场路径记录",
                    color = RouteLime,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    if (tracking) "TRACKING" else "STANDBY",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black
                )

                Text(
                    message,
                    color = Color(0xFFD1DCE0),
                    style = MaterialTheme.typography.bodySmall
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    MetricTile(
                        "定位点",
                        points.size.toString(),
                        Modifier.weight(1f)
                    )

                    MetricTile(
                        "路程",
                        "${"%.1f".format(distanceMeters)} m",
                        Modifier.weight(1f)
                    )

                    MetricTile(
                        "巡检员",
                        inspectorName.take(6),
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // 高德地图
        RouteMapPreview(
            points = points.toList(),
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp),
            isTracking = tracking
        )

        Text(
            "最近定位",
            color = RouteInk,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        val latest = points.lastOrNull()

        Text(
            latest?.let {
                "${it.latitude}, ${it.longitude}"
            } ?: "等待第一个定位点…",
            color = Color(0xFF617380),
            style = MaterialTheme.typography.bodySmall
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            OutlinedButton(
                enabled = !tracking,
                onClick = {
                    startUpdates()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
            ) {
                Text("开始定位")
            }

            Button(
                enabled = tracking,
                onClick = {

                    stopUpdates()

                    val finishedAt = System.currentTimeMillis()

                    val route = RouteRecord(
                        inspectorName = inspectorName,
                        startedAt = startedAt,
                        endedAt = finishedAt,
                        pointCount = points.size,
                        distanceMeters = distanceMeters,
                        pointsJson = pointsToJson(points.toList())
                    )

                    if (points.isNotEmpty()) {

                        onSaveRoute(route)
                        message = "轨迹已保存到本机档案。"

                    } else {

                        message = "本次没有采集到定位点，未生成轨迹记录。"
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),

                colors = ButtonDefaults.buttonColors(
                    containerColor = RouteInk
                )
            ) {
                Text("结束并保存")
            }
        }
    }
}


// ============================================================
// 高德地图组件
// ============================================================

private object AMapPrivacyGate {
    @Volatile
    private var initialized = false

    fun ensureInitialized(context: Context) {
        if (initialized) return

        synchronized(this) {
            if (!initialized) {
                MapsInitializer.updatePrivacyShow(context, true, true)
                MapsInitializer.updatePrivacyAgree(context, true)
                initialized = true
            }
        }
    }
}

private data class RouteBounds(
    val minLatitude: Double,
    val maxLatitude: Double,
    val minLongitude: Double,
    val maxLongitude: Double,
) {
    fun contains(point: LatLng): Boolean =
        point.latitude in minLatitude..maxLatitude &&
            point.longitude in minLongitude..maxLongitude
}

private class RouteMapController(
    context: Context,
    private val map: AMap,
) {
    private val converter = CoordinateConverter(context)
    private var polyline: Polyline? = null
    private var startMarker: Marker? = null
    private var endMarker: Marker? = null
    private var renderedPoints: List<TrackPoint>? = null
    private var renderedCoordinates: List<LatLng>? = null
    private var renderedTracking = false
    private var hasPositionedInitialView = false
    private var hasPositionedRoute = false
    private var followRoute = true
    private var toleratedRouteBounds: RouteBounds? = null

    init {
        map.uiSettings.apply {
            isZoomControlsEnabled = false
            isCompassEnabled = true
            isScaleControlsEnabled = true
        }
        // 用户主动拖动或缩放后，不再用后续定位点强制夺回相机。
        map.setOnMapTouchListener {
            followRoute = false
        }
    }

    fun update(points: List<TrackPoint>, isTracking: Boolean) {
        val pointSnapshot = points.toList()
        val pointsChanged = pointSnapshot != renderedPoints
        val coordinates = if (pointsChanged) {
            renderedPoints = pointSnapshot
            pointSnapshot.map(::toAmapPoint)
        } else {
            renderedCoordinates.orEmpty()
        }

        if (pointsChanged) {
            renderedCoordinates = coordinates
            updateOverlays(coordinates)
            updateCamera(coordinates)
        }

        if (isTracking != renderedTracking) {
            renderedTracking = isTracking
            updateMarkerTitles(coordinates.size)
        }
    }

    private fun toAmapPoint(point: TrackPoint): LatLng {
        val source = LatLng(point.latitude, point.longitude)
        return if (CoordinateConverter.isAMapDataAvailable(point.latitude, point.longitude)) {
            converter
                .from(CoordinateConverter.CoordType.GPS)
                .coord(source)
                .convert()
        } else {
            source
        }
    }

    private fun updateOverlays(coordinates: List<LatLng>) {
        if (coordinates.size >= 2) {
            val routeLine = polyline ?: map.addPolyline(
                PolylineOptions()
                    .width(9f)
                    .color(AndroidColor.rgb(23, 43, 58))
                    .geodesic(true)
            ).also {
                polyline = it
            }
            routeLine.setPoints(coordinates)
            routeLine.isVisible = true
        } else {
            polyline?.isVisible = false
        }

        if (coordinates.isEmpty()) {
            startMarker?.isVisible = false
            endMarker?.isVisible = false
            return
        }

        val start = startMarker ?: map.addMarker(
            MarkerOptions()
                .position(coordinates.first())
                .title("巡检起点")
        ).also {
            startMarker = it
        }
        start.position = coordinates.first()
        start.isVisible = true

        val end = endMarker ?: map.addMarker(
            MarkerOptions()
                .position(coordinates.last())
                .title("巡检终点")
        ).also {
            endMarker = it
        }
        end.position = coordinates.last()
        end.isVisible = coordinates.size >= 2
        updateMarkerTitles(coordinates.size)
    }

    private fun updateMarkerTitles(pointCount: Int) {
        startMarker?.title = if (renderedTracking && pointCount == 1) {
            "当前位置（起点）"
        } else {
            "巡检起点"
        }
        endMarker?.title = if (renderedTracking) {
            "当前位置"
        } else {
            "巡检终点"
        }
    }

    private fun updateCamera(coordinates: List<LatLng>) {
        if (coordinates.isEmpty()) {
            if (!hasPositionedInitialView) {
                map.moveCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(35.8617, 104.1954),
                        4.5f
                    )
                )
                hasPositionedInitialView = true
            }

            // 新一次轨迹从空列表开始时重新启用自动适配。
            if (hasPositionedRoute) {
                followRoute = true
            }
            hasPositionedRoute = false
            toleratedRouteBounds = null
            return
        }

        val currentTolerance = toleratedRouteBounds
        val shouldFit = !hasPositionedRoute ||
            (followRoute && coordinates.any { currentTolerance?.contains(it) != true })

        if (shouldFit) {
            fitRoute(coordinates)
            hasPositionedRoute = true
            toleratedRouteBounds = createToleratedBounds(coordinates)
        }
    }

    private fun fitRoute(coordinates: List<LatLng>) {
        val distinctCoordinates = coordinates.distinct()
        if (distinctCoordinates.size == 1) {
            map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    distinctCoordinates.first(),
                    17f
                )
            )
            return
        }

        val boundsBuilder = com.amap.api.maps.model.LatLngBounds.Builder()
        distinctCoordinates.forEach(boundsBuilder::include)
        map.moveCamera(
            CameraUpdateFactory.newLatLngBounds(
                boundsBuilder.build(),
                80
            )
        )
    }

    private fun createToleratedBounds(coordinates: List<LatLng>): RouteBounds {
        val minLatitude = coordinates.minOf { it.latitude }
        val maxLatitude = coordinates.maxOf { it.latitude }
        val minLongitude = coordinates.minOf { it.longitude }
        val maxLongitude = coordinates.maxOf { it.longitude }
        val latitudePadding = maxOf(maxLatitude - minLatitude, 0.0006) * 0.25
        val longitudePadding = maxOf(maxLongitude - minLongitude, 0.0006) * 0.25

        return RouteBounds(
            minLatitude = minLatitude - latitudePadding,
            maxLatitude = maxLatitude + latitudePadding,
            minLongitude = minLongitude - longitudePadding,
            maxLongitude = maxLongitude + longitudePadding,
        )
    }
}

private class RouteMapViewHolder {
    var mapView: TextureMapView? = null
    var controller: RouteMapController? = null

    fun dispose() {
        controller = null
        mapView?.onPause()
        mapView?.onDestroy()
        mapView = null
    }
}

@Composable
fun RouteMapPreview(
    points: List<TrackPoint>,
    modifier: Modifier = Modifier,
    isTracking: Boolean = false
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mapViewHolder = remember { RouteMapViewHolder() }

    // 地图隐私授权
    val prefs = remember(context) {
        context.getSharedPreferences(
            "amap_privacy",
            Context.MODE_PRIVATE
        )
    }

    var privacyAccepted by remember {
        mutableStateOf(
            prefs.getBoolean("accepted", false)
        )
    }

    var showPrivacyDialog by remember {
        mutableStateOf(!privacyAccepted)
    }

    if (showPrivacyDialog) {

        AlertDialog(
            onDismissRequest = {
                showPrivacyDialog = false
            },

            title = {
                Text("地图服务隐私说明")
            },

            text = {
                Text(
                    "本功能使用高德开放平台地图 SDK，" +
                            "用于展示地图及巡检轨迹。" +
                            "相关服务可能处理设备信息和位置信息。" +
                            "请阅读高德地图隐私政策后决定是否使用。"
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        AMapPrivacyGate.ensureInitialized(context)
                        prefs.edit()
                            .putBoolean("accepted", true)
                            .apply()

                        privacyAccepted = true
                        showPrivacyDialog = false
                    }
                ) {
                    Text("同意并使用")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        showPrivacyDialog = false
                    }
                ) {
                    Text("暂不同意")
                }
            }
        )
    }

    if (!privacyAccepted) {

        Box(
            modifier = modifier.background(
                Color(0xFFE5EADF),
                RoundedCornerShape(20.dp)
            ),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text("地图服务暂不可用")

                Text(
                    "需要同意地图隐私说明后才能加载地图。",
                    color = Color.Gray
                )

                Button(
                    onClick = {
                        showPrivacyDialog = true
                    }
                ) {
                    Text("查看隐私说明")
                }
            }
        }

        return
    }

    // 所有 MapView 创建前，在每个进程中只执行一次隐私合规初始化。
    AMapPrivacyGate.ensureInitialized(context)

    // Android View 容器
    AndroidView(
        modifier = modifier.background(
            Color(0xFFE5EADF),
            RoundedCornerShape(20.dp)
        ),

        factory = { ctx ->

            TextureMapView(ctx).apply {

                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )

                onCreate(Bundle())
                mapViewHolder.mapView = this
            }
        },

        update = { view ->
            val controller = mapViewHolder.controller ?: RouteMapController(
                context = context,
                map = view.map,
            ).also {
                mapViewHolder.controller = it
            }
            controller.update(points, isTracking)
        }
    )

    // 生命周期管理
    DisposableEffect(lifecycleOwner, mapViewHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    mapViewHolder.mapView?.onResume()
                }

                Lifecycle.Event.ON_PAUSE -> {
                    mapViewHolder.mapView?.onPause()
                }

                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        if (
            lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.RESUMED)
        ) {
            mapViewHolder.mapView?.onResume()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapViewHolder.dispose()
        }
    }
}


// ============================================================
// 历史轨迹列表
// ============================================================

@Composable
fun RouteHistoryScreen(
    routes: List<RouteRecord>,
    onBack: () -> Unit,
    onOpen: (RouteRecord) -> Unit,
    onExport: (RouteRecord) -> Unit
) {

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F0))
            .safeDrawingPadding()
            .padding(20.dp),

        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Column {

                Text(
                    "ROUTE ARCHIVE / GPX",
                    color = Color(0xFF617380),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "轨迹回看",
                    color = RouteInk,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black
                )
            }

            TextButton(onClick = onBack) {
                Text("返回")
            }
        }

        if (routes.isEmpty()) {

            InfoPanel(
                "还没有轨迹",
                "进入巡检轨迹页，开始定位并结束保存，即可在这里回看。"
            )

        } else {

            LazyColumn(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                items(routes, key = { it.id }) { route ->

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {

                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(16.dp),

                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {

                            Text(
                                "路线 #${route.id}",
                                color = RouteInk,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "${DateFormat.getDateTimeInstance().format(Date(route.startedAt))} · ${route.inspectorName}",
                                color = Color(0xFF617380),
                                style = MaterialTheme.typography.bodySmall
                            )

                            Text(
                                "${route.pointCount} 个定位点 / ${"%.1f".format(route.distanceMeters)} 米",
                                color = RouteInk
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                OutlinedButton(
                                    onClick = {
                                        onOpen(route)
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("回看路线")
                                }

                                Button(
                                    onClick = {
                                        onExport(route)
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = RouteInk
                                    )
                                ) {
                                    Text("导出 GPX")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


// ============================================================
// 历史轨迹详情
// ============================================================

@Composable
fun RouteDetailScreen(
    route: RouteRecord,
    onBack: () -> Unit
) {

    val points = remember(route.pointsJson) {
        pointsFromJson(route.pointsJson)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F0))
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),

        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        TextButton(onClick = onBack) {
            Text("← 返回轨迹档案")
        }

        Text(
            "ROUTE / ${route.id}",
            color = Color(0xFF617380),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            "巡检路径回放",
            color = RouteInk,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )

        // 历史轨迹使用同一个高德地图组件
        RouteMapPreview(
            points = points,
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp),
            isTracking = false
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            MetricTile(
                "定位点",
                route.pointCount.toString(),
                Modifier.weight(1f)
            )

            MetricTile(
                "距离",
                "${"%.1f".format(route.distanceMeters)} m",
                Modifier.weight(1f)
            )
        }

        Text(
            "起点：${DateFormat.getDateTimeInstance().format(Date(route.startedAt))}",
            color = Color(0xFF617380)
        )

        Text(
            "终点：${DateFormat.getDateTimeInstance().format(Date(route.endedAt))}",
            color = Color(0xFF617380)
        )

        Text(
            "坐标来源：Android LocationManager。GPS 原始坐标在地图展示时转换为高德坐标。",
            color = Color(0xFF617380),
            style = MaterialTheme.typography.bodySmall
        )
    }
}
