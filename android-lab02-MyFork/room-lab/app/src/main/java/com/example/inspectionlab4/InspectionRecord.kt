package com.example.inspectionlab4

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "inspection_records")
data class InspectionRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: String,
    val deviceName: String,
    val location: String,
    val inspectorName: String,
    val recordedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val note: String = "",
    @ColumnInfo(defaultValue = "'正常'") val condition: String = "正常",
    @ColumnInfo(defaultValue = "'[]'") val photoPathsJson: String = "[]",
    val latitude: Double? = null,
    val longitude: Double? = null,
)

fun photoPathsFromJson(json: String): List<String> = try {
    val array = org.json.JSONArray(json)
    List(array.length()) { index -> array.getString(index) }
} catch (_: Exception) {
    emptyList()
}

fun photoPathsToJson(paths: List<String>): String =
    org.json.JSONArray(paths).toString()
