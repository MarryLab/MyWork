package com.example.inspectionlab4

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
fun InspectionHistoryScreen(
    records: List<InspectionRecord>,
    onBack: () -> Unit,
    onOpenRecord: (Long) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F5F0)).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("ARCHIVE / LOCAL DATABASE", color = Color(0xFF617380), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("巡检档案", color = Color(0xFF172B3A), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            }
            TextButton(onClick = onBack) { Text("返回") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("档案总数", records.size.toString(), Modifier.weight(1f))
            MetricTile("故障记录", records.count { it.condition == "故障" }.toString(), Modifier.weight(1f))
            MetricTile("附带照片", records.count { photoPathsFromJson(it.photoPathsJson).isNotEmpty() }.toString(), Modifier.weight(1f))
        }
        if (records.isEmpty()) {
            InfoPanel("档案库还是空的", "完成一次设备巡检并保存，记录就会自动出现在这里。")
        } else {
            Text("点击任意条目查看完整记录与现场照片", color = Color(0xFF617380), style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(records, key = { it.id }) { record ->
                    Card(
                        Modifier.fillMaxWidth().clickable { onOpenRecord(record.id) },
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(44.dp).background(Color(0xFFE9F0E2), RoundedCornerShape(14.dp)), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text("#${record.id}", color = Color(0xFF172B3A), fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(record.deviceName, color = Color(0xFF172B3A), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${record.location}  ·  ${record.inspectorName}", color = Color(0xFF617380), style = MaterialTheme.typography.bodySmall)
                                Text(DateFormat.getDateTimeInstance().format(Date(record.recordedAt)), color = Color(0xFF617380), style = MaterialTheme.typography.labelSmall)
                            }
                            AssistChip(onClick = { onOpenRecord(record.id) }, label = { Text(record.condition) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InspectionRecordDetailScreen(record: InspectionRecord, onBack: () -> Unit) {
    val photos = photoPathsFromJson(record.photoPathsJson)
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F5F0)).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text("← 返回档案") }
        Text("RECORD / ${record.id}", color = Color(0xFF617380), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text(record.deviceName, color = Color(0xFF172B3A), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172B3A)), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailLine("设备编号", record.taskId)
                DetailLine("所在位置", record.location)
                DetailLine("巡检人员", record.inspectorName)
                DetailLine("巡检结论", record.condition)
                DetailLine("记录时间", DateFormat.getDateTimeInstance().format(Date(record.recordedAt)))
                if (record.latitude != null && record.longitude != null) {
                    DetailLine("采样坐标", "${record.latitude}, ${record.longitude}")
                }
            }
        }
        Text("现场备注", color = Color(0xFF172B3A), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Text(record.note.ifBlank { "未填写备注" }, Modifier.fillMaxWidth().padding(16.dp), color = Color(0xFF344B5A))
        }
        Text("现场照片 · ${photos.size} 张", color = Color(0xFF172B3A), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (photos.isEmpty()) Text("本次巡检没有添加照片。", color = Color(0xFF617380))
        else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(photos) { path -> PhotoPreview(path, Modifier.fillMaxWidth().height(210.dp)) }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color(0xFFC3D0D5), style = MaterialTheme.typography.bodySmall)
        Text(value, color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
