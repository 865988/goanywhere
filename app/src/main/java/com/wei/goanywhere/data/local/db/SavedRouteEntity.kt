package com.wei.goanywhere.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wei.goanywhere.core.model.Bd09Point

@Entity(tableName = "saved_routes")
data class SavedRouteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "waypoints_serialized")
    val waypointsSerialized: String,
    @ColumnInfo(name = "waypoint_count")
    val waypointCount: Int,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Double,
    @ColumnInfo(name = "timestamp_millis")
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun toBd09Points(): List<Bd09Point> = deserializeWaypoints(waypointsSerialized)

    companion object {
        fun serializeWaypoints(points: List<Bd09Point>): String =
            points.joinToString(";") { "${it.longitude},${it.latitude}" }

        fun deserializeWaypoints(serialized: String): List<Bd09Point> =
            serialized.split(';')
                .mapNotNull { token ->
                    val parts = token.split(',')
                    if (parts.size != 2) return@mapNotNull null
                    val lng = parts[0].toDoubleOrNull() ?: return@mapNotNull null
                    val lat = parts[1].toDoubleOrNull() ?: return@mapNotNull null
                    Bd09Point(longitude = lng, latitude = lat)
                }
    }
}
