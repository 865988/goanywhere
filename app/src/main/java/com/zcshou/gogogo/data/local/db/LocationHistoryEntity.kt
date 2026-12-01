package com.zcshou.gogogo.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "location_history",
    indices = [
        Index(value = ["wgs84Lng", "wgs84Lat"], unique = true),
        Index(value = ["timestampMillis"])
    ]
)
data class LocationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val wgs84Lng: Double,
    val wgs84Lat: Double,
    val bd09Lng: Double,
    val bd09Lat: Double,
    val timestampMillis: Long
)
