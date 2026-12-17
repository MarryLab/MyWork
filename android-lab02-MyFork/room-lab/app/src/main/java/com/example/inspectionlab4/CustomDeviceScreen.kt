package com.example.inspectionlab4

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.UUID

@Composable
fun CustomDeviceScreen(onBack: () -> Unit, onContinue: (InspectionTask) -> Unit) {
    var deviceName by remember { mutableStateOf("") }
    var building by remember { mutableStateOf("实验楼") }
    var room by remember { mutableStateOf("A203") }
    var assetCode by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F5F0)).safeDrawingPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("← 返回工作台") }
        Text("LOCAL ASSET / CUSTOM", color = Color(0xFF617380), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        Text("自定义设备建档", color = Color(0xFF172B3A), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Text("适用于临时设备、未纳入接口清单的仪器。建档后直接进入现场检查表。", color = Color(0xFF617380))
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(deviceName, { deviceName = it }, label = { Text("设备名称 *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(building, { building = it }, label = { Text("楼栋 / 区域") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(room, { room = it }, label = { Text("教室 / 房间") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(assetCode, { assetCode = it }, label = { Text("资产编号（可选）") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            enabled = deviceName.isNotBlank() && room.isNotBlank(),
            onClick = {
                val label = assetCode.trim().ifBlank { "LOCAL-${UUID.randomUUID().toString().take(8)}" }
                onContinue(InspectionTask(label, deviceName.trim(), "${building.trim()} ${room.trim()}", "待巡检"))
            }, modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF172B3A)),
        ) { Text("创建并进入巡检", fontWeight = FontWeight.Bold) }
    }
}
