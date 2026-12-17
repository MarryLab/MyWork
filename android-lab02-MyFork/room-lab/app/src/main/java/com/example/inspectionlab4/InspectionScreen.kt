package com.example.inspectionlab4

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

private val Ink = Color(0xFF172B3A)
private val MutedInk = Color(0xFF617380)
private val Lime = Color(0xFFD5F36A)

@Composable
fun InspectionScreen(
    controller: InspectionController,
    onBack: () -> Unit,
    onOpenTask: (InspectionTask) -> Unit,
) {
    val state = controller.state
    val loading = state.phase == LoadPhase.LOADING
    var pendingOnly by remember { mutableStateOf(false) }
    var keyword by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F5F0)).safeDrawingPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("FIELD / 02", color = MutedInk, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("设备清单", color = Ink, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            }
            TextButton(onClick = onBack) { Text("返回工作台") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("A203", "A204").forEach { room ->
                FilterChip(
                    selected = controller.room == room,
                    enabled = !loading,
                    onClick = { controller.selectRoom(room) },
                    label = { Text(room) },
                    modifier = Modifier.testTag("room_$room"),
                )
            }
            Spacer(Modifier.weight(1f))
            Button(enabled = !loading, onClick = { controller.load() }, modifier = Modifier.testTag("load")) {
                Text(if (loading) "查询中" else "查询设备")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DemoScenario.entries.forEach { scenario ->
                if (scenario == DemoScenario.NORMAL || scenario == DemoScenario.EMPTY || scenario == DemoScenario.ERROR || scenario == DemoScenario.SLOW) {
                    FilterChip(
                        selected = controller.scenario == scenario,
                        enabled = !loading,
                        onClick = { controller.selectScenario(scenario) },
                        label = { Text(scenario.label) },
                    )
                }
            }
        }
        when (state.phase) {
            LoadPhase.INITIAL -> InfoPanel("等待设备数据", "选择教室后发起接口请求。真实返回结果会显示在此处。")
            LoadPhase.LOADING -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("正在连接巡检服务…", color = MutedInk)
                    TextButton(onClick = { controller.cancel() }, modifier = Modifier.testTag("cancel")) { Text("取消") }
                }
            }
            LoadPhase.EMPTY -> InfoPanel("没有匹配设备", "当前教室返回空数据。可以切换教室或检查测试服务。")
            LoadPhase.ERROR -> InfoPanel("请求未完成", state.message.ifBlank { "网络或数据解析异常" }, isError = true,
                action = { OutlinedButton(onClick = { controller.load(retry = true) }, modifier = Modifier.testTag("retry")) { Text("重新请求") } })
            LoadPhase.SUCCESS -> {
                val done = state.tasks.count { it.status == "已完成" }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile("设备总数", state.tasks.size.toString(), Modifier.weight(1f))
                    MetricTile("待处理", (state.tasks.size - done).toString(), Modifier.weight(1f))
                    MetricTile("已完成", done.toString(), Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = keyword, onValueChange = { keyword = it }, modifier = Modifier.fillMaxWidth(),
                    singleLine = true, label = { Text("搜索设备名称 / 位置") },
                )
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    FilterChip(selected = !pendingOnly, onClick = { pendingOnly = false }, label = { Text("全部设备") })
                    Spacer(Modifier.width(8.dp))
                    FilterChip(selected = pendingOnly, onClick = { pendingOnly = true }, label = { Text("只看待巡检") })
                }
                val visible = state.tasks.filter { task ->
                    (!pendingOnly || task.status != "已完成") &&
                        (keyword.isBlank() || task.deviceName.contains(keyword, true) || task.location.contains(keyword, true))
                }
                Text("${controller.room} / ${visible.size} 项结果", color = MutedInk, style = MaterialTheme.typography.labelMedium)
                LazyColumn(Modifier.weight(1f).testTag("tasks"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(visible, key = { it.id }) { task ->
                        Card(
                            Modifier.fillMaxWidth().clickable { onOpenTask(task) }.testTag("task_${task.id}"),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(42.dp).background(Color(0xFFE9F0E2), RoundedCornerShape(13.dp)), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    Text("机", color = Ink, fontWeight = FontWeight.Black)
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(task.deviceName, color = Ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${task.id}  ·  ${task.location}", color = MutedInk, style = MaterialTheme.typography.bodySmall)
                                }
                                AssistChip(onClick = { onOpenTask(task) }, label = { Text(if (task.status == "已完成") "查看" else "巡检") })
                            }
                        }
                    }
                    if (visible.isEmpty()) item { InfoPanel("没有搜索结果", "试试缩短关键词，或切换到全部设备。") }
                }
            }
        }
    }
}

@Composable
fun InfoPanel(title: String, detail: String, isError: Boolean = false, action: (@Composable () -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = if (isError) Color(0xFFFFEFEC) else Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Ink, fontWeight = FontWeight.Bold)
            Text(detail, color = MutedInk)
            action?.invoke()
        }
    }
}

@Composable
fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFFE8EDDF)), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            Text(label, color = MutedInk, style = MaterialTheme.typography.labelSmall)
        }
    }
}
