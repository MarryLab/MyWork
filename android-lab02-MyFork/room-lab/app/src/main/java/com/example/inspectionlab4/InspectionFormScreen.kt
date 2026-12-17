package com.example.inspectionlab4

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

@Composable
fun InspectionFormScreen(
    task: InspectionTask,
    onBack: () -> Unit,
    onSave: (note: String, condition: String, photoPaths: List<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf("正常") }
    var photoPaths by remember { mutableStateOf(emptyList<String>()) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var photoMessage by remember { mutableStateOf("") }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            photoPaths = (photoPaths + file.absolutePath).take(3)
            photoMessage = "现场照片已加入（最多 3 张）"
        } else {
            file?.delete()
            photoMessage = "未获取到照片，请重试"
        }
        pendingCameraFile = null
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    uris.take((3 - photoPaths.size).coerceAtLeast(0)).mapNotNull { uri -> copyImageToApp(context, uri) }
                }
                photoPaths = (photoPaths + copied).take(3)
                photoMessage = if (photoPaths.size == 3) "已达到 3 张照片上限" else "已添加 ${copied.size} 张照片"
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF4F5F0)).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("FIELD / INSPECTION", color = Color(0xFF617380), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text("现场检查单", color = Color(0xFF172B3A), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            }
            TextButton(onClick = onBack) { Text("取消") }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF172B3A)), shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(task.deviceName, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${task.id}  /  ${task.location}", color = Color(0xFFC8D4D8))
                Text("请记录现场状态，保存后会写入本机历史数据库。", color = Color(0xFFC8D4D8), style = MaterialTheme.typography.bodySmall)
            }
        }
        Text("设备状态", color = Color(0xFF172B3A), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("正常", "需关注", "故障").forEach { item ->
                FilterChip(selected = condition == item, onClick = { condition = item }, label = { Text(item) })
            }
        }
        OutlinedTextField(
            value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("现场备注") }, placeholder = { Text("例如：电源接触正常，HDMI 接口松动……") },
            minLines = 3,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("现场影像", style = MaterialTheme.typography.titleMedium, color = Color(0xFF172B3A), fontWeight = FontWeight.Bold)
            Text("${photoPaths.size} / 3", color = Color(0xFF617380))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = photoPaths.size < 3, onClick = {
                val dir = File(context.filesDir, "inspection_photos").apply { mkdirs() }
                val file = File(dir, "camera_${UUID.randomUUID()}.jpg")
                file.createNewFile()
                val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                pendingCameraFile = file
                cameraLauncher.launch(uri)
            }) { Text("拍照") }
            OutlinedButton(enabled = photoPaths.size < 3, onClick = { galleryLauncher.launch("image/*") }) { Text("从相册选择") }
        }
        if (photoPaths.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(photoPaths.size) { index ->
                    Box {
                        PhotoPreview(photoPaths[index], Modifier.size(88.dp).background(Color.LightGray, RoundedCornerShape(12.dp)))
                        TextButton(onClick = { photoPaths = photoPaths.filterIndexed { i, _ -> i != index } }) {
                            Text("移除", color = Color(0xFFB84436))
                        }
                    }
                }
            }
        }
        if (photoMessage.isNotBlank()) Text(photoMessage, color = Color(0xFF617380), style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { onSave(note.trim(), condition, photoPaths) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF172B3A)),
        ) { Text("保存巡检记录", fontWeight = FontWeight.Bold) }
    }
}

private suspend fun copyImageToApp(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    try {
        val directory = File(context.filesDir, "inspection_photos").apply { mkdirs() }
        val output = File(directory, "gallery_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input -> output.outputStream().use { out -> input.copyTo(out) } }
        if (output.exists() && output.length() > 0) output.absolutePath else null
    } catch (_: Exception) { null }
}
