package com.example.inspectionlab4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val AppBackground = Color(0xFFF4F5F0)
private val AppInk = Color(0xFF172B3A)
private val AppMute = Color(0xFF617380)
private val AppLime = Color(0xFFD5F36A)

private enum class AppPage { HOME, TASKS, CUSTOM, FORM, RECORDS, RECORD_DETAIL, TRACKING, ROUTES, ROUTE_DETAIL, SETTINGS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            val colors = lightColorScheme(
                primary = AppInk,
                onPrimary = Color.White,
                secondary = Color(0xFF5C7A4C),
                background = AppBackground,
                surface = Color.White,
                onSurface = AppInk,
            )
            MaterialTheme(colorScheme = colors) {
                InspectionApp(
                    recordDao = InspectionDatabase.get(applicationContext).recordDao(),
                    routeDao = InspectionDatabase.get(applicationContext).routeDao(),
                )
            }
        }
    }
}

@Composable
fun InspectionApp(recordDao: InspectionRecordDao, routeDao: RouteRecordDao) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { InspectionController(scope) }
    val records by remember(recordDao) { recordDao.observeAll() }.collectAsState(initial = emptyList())
    val routes by remember(routeDao) { routeDao.observeAll() }.collectAsState(initial = emptyList())
    val inspectorName by remember(context) { InspectorNameStore.observe(context) }.collectAsState(initial = "读取中…")
    var page by remember { mutableStateOf(AppPage.HOME) }
    var selectedTask by remember { mutableStateOf<InspectionTask?>(null) }
    var selectedRecordId by remember { mutableLongStateOf(-1L) }
    var selectedRouteId by remember { mutableLongStateOf(-1L) }

    val goHome: () -> Unit = { page = AppPage.HOME }
    BackHandler(enabled = page != AppPage.HOME) {
        page = when (page) {
            AppPage.FORM -> if (selectedTask != null && controller.state.tasks.none { it.id == selectedTask!!.id }) AppPage.CUSTOM else AppPage.TASKS
            AppPage.RECORD_DETAIL -> AppPage.RECORDS
            AppPage.ROUTE_DETAIL -> AppPage.ROUTES
            else -> AppPage.HOME
        }
    }

    when (page) {
        AppPage.HOME -> InspectionHome(
            inspectorName = inspectorName,
            recordCount = records.size,
            routeCount = routes.size,
            faultCount = records.count { it.condition == "故障" },
            onTasks = { page = AppPage.TASKS },
            onCustom = { page = AppPage.CUSTOM },
            onRecords = { page = AppPage.RECORDS },
            onTracking = { page = AppPage.TRACKING },
            onRoutes = { page = AppPage.ROUTES },
            onSettings = { page = AppPage.SETTINGS },
        )
        AppPage.TASKS -> InspectionScreen(
            controller = controller,
            onBack = goHome,
            onOpenTask = { task -> selectedTask = task; page = AppPage.FORM },
        )
        AppPage.CUSTOM -> CustomDeviceScreen(
            onBack = goHome,
            onContinue = { task -> selectedTask = task; page = AppPage.FORM },
        )
        AppPage.FORM -> {
            val task = selectedTask
            if (task == null) {
                page = AppPage.TASKS
            } else InspectionFormScreen(task, onBack = {
                page = if (controller.state.tasks.none { it.id == task.id }) AppPage.CUSTOM else AppPage.TASKS
            }, onSave = { note, condition, photos ->
                scope.launch {
                    val name = InspectorNameStore.observe(context).first()
                    recordDao.insert(
                        InspectionRecord(
                            taskId = task.id,
                            deviceName = task.deviceName,
                            location = task.location,
                            inspectorName = name,
                            note = note,
                            condition = condition,
                            photoPathsJson = photoPathsToJson(photos),
                        )
                    )
                    page = AppPage.RECORDS
                }
            })
        }
        AppPage.RECORDS -> InspectionHistoryScreen(
            records = records,
            onBack = goHome,
            onOpenRecord = { id -> selectedRecordId = id; page = AppPage.RECORD_DETAIL },
        )
        AppPage.RECORD_DETAIL -> {
            val record = records.firstOrNull { it.id == selectedRecordId }
            if (record == null) InfoPanel("记录不存在", "该记录可能已被删除。", action = { TextButton(onClick = { page = AppPage.RECORDS }) { Text("返回") } })
            else InspectionRecordDetailScreen(record, onBack = { page = AppPage.RECORDS })
        }
        AppPage.TRACKING -> LocationTrackingScreen(
            inspectorName = inspectorName,
            onBack = goHome,
            onSaveRoute = { route ->
                scope.launch {
                    routeDao.insert(route)
                    page = AppPage.ROUTES
                }
            },
        )
        AppPage.ROUTES -> RouteArchiveWithExport(
            routes = routes,
            onBack = goHome,
            onOpen = { route -> selectedRouteId = route.id; page = AppPage.ROUTE_DETAIL },
        )
        AppPage.ROUTE_DETAIL -> {
            val route = routes.firstOrNull { it.id == selectedRouteId }
            if (route == null) InfoPanel("轨迹不存在", "该轨迹可能已被删除。", action = { TextButton(onClick = { page = AppPage.ROUTES }) { Text("返回") } })
            else RouteDetailScreen(route, onBack = { page = AppPage.ROUTES })
        }
        AppPage.SETTINGS -> Column(Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = goHome) { Text("← 返回工作台") }
            Text("巡检配置", color = AppInk, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("当前巡检员", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InspectorNameSettings()
                }
            }
            InfoPanel("本机数据说明", "巡检员配置使用 Preferences DataStore；巡检档案与轨迹使用 Room 数据库。照片复制到应用私有目录，不依赖相册原始 URI。")
        }
    }
}


@Composable
private fun RouteArchiveWithExport(routes: List<RouteRecord>, onBack: () -> Unit, onOpen: (RouteRecord) -> Unit) {
    val context = LocalContext.current
    var routeToExport by remember { mutableStateOf<RouteRecord?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/gpx+xml")) { uri ->
        val route = routeToExport
        if (uri != null && route != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(route.toGpx()) }
            } catch (_: Exception) { }
        }
        routeToExport = null
    }
    RouteHistoryScreen(
        routes = routes,
        onBack = onBack,
        onOpen = onOpen,
        onExport = { route ->
            routeToExport = route
            exportLauncher.launch("campus-route-${route.id}.gpx")
        },
    )
}

@Composable
fun InspectionHome(
    inspectorName: String,
    recordCount: Int,
    routeCount: Int,
    faultCount: Int,
    onTasks: () -> Unit,
    onCustom: () -> Unit,
    onRecords: () -> Unit,
    onTracking: () -> Unit,
    onRoutes: () -> Unit,
    onSettings: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(AppBackground).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("CAMPUS / FACILITY OPS", color = AppMute, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("FIELDNOTE", color = AppInk, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            }
            TextButton(onClick = onSettings) { Text("设置  ↗") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = AppInk), shape = RoundedCornerShape(26.dp)) {
            Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("LIVE / INSPECTION", color = AppLime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text("NO. 026", color = Color(0xFFBAC8CD), style = MaterialTheme.typography.labelSmall)
                }
                Text("让每一次\n巡检都有迹可循。", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text("你好，$inspectorName", color = Color(0xFFCCD7D9), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeStat("档案", recordCount.toString())
                    HomeStat("轨迹", routeCount.toString())
                    HomeStat("故障", faultCount.toString())
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("工作入口", color = AppInk, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text("WORKSPACE / 01", color = AppMute, style = MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeActionCard("01", "设备查询", "联网获取清单", Modifier.weight(1f), onTasks, dark = true)
            HomeActionCard("02", "自定义建档", "添加临时设备", Modifier.weight(1f), onCustom)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeActionCard("03", "现场轨迹", "GPS 连续定位", Modifier.weight(1f), onTracking)
            HomeActionCard("04", "巡检档案", "详情与照片回查", Modifier.weight(1f), onRecords)
        }
        Card(
            Modifier.fillMaxWidth().clickable(onClick = onRoutes),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFE5EADF)),
            shape = RoundedCornerShape(18.dp),
        ) {
            Row(Modifier.fillMaxWidth().padding(17.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ROUTE ARCHIVE", color = AppMute, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text("轨迹回放与 GPX 导出", color = AppInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text("↗", color = AppInk, style = MaterialTheme.typography.headlineMedium)
            }
        }
        Text("FIELDNOTE  ·  CAMPUS EQUIPMENT INSPECTION", color = AppMute, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HomeStat(label: String, value: String) {
    Column(Modifier.background(Color(0xFF294253), RoundedCornerShape(14.dp)).padding(horizontal = 13.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(value, color = AppLime, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
        Text(label, color = Color(0xFFD0D9DC), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HomeActionCard(number: String, title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit, dark: Boolean = false) {
    Card(
        modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = if (dark) Color(0xFFDDE8D0) else Color.White),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.fillMaxWidth().height(126.dp).padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(number, color = if (dark) Color(0xFF557244) else AppMute, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = AppInk, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, color = AppMute, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
