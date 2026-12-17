package com.example.inspectionlab4

import androidx.room.Entity
import androidx.room.PrimaryKey
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Entity(tableName = "route_records")
data class RouteRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val inspectorName: String,
    val startedAt: Long,
    val endedAt: Long,
    val pointCount: Int,
    val distanceMeters: Float,
    val pointsJson: String,
)

data class TrackPoint(
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long,
)

fun pointsToJson(points: List<TrackPoint>): String {
    val array = JSONArray()
    points.forEach { point ->
        array.put(JSONObject().apply {
            put("lat", point.latitude)
            put("lon", point.longitude)
            put("time", point.timestamp)
        })
    }
    return array.toString()
}

fun pointsFromJson(json: String): List<TrackPoint> = try {
    val array = JSONArray(json)
    List(array.length()) { index ->
        val item = array.getJSONObject(index)
        TrackPoint(item.getDouble("lat"), item.getDouble("lon"), item.getLong("time"))
    }
} catch (_: Exception) {
    emptyList()
}

fun RouteRecord.toGpx(): String {
    val points = pointsFromJson(pointsJson)
    val utcFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val body = points.joinToString("\n") { point ->
        "<trkpt lat=\"${point.latitude}\" lon=\"${point.longitude}\"><time>${utcFormat.format(Date(point.timestamp))}</time></trkpt>"
    }
    return """<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1" creator="Campus Fieldnote" xmlns="http://www.topografix.com/GPX/1/1">
  <trk><name>Campus inspection route #$id</name><trkseg>
$body
  </trkseg></trk>
</gpx>"""
}
