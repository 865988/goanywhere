package com.wei.goanywhere.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "search_history",
    indices = [
        Index(value = ["keyword"], unique = true),
        Index(value = ["timestampMillis"])
    ]
)
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val keyword: String,
    val description: String,
    val isLocationResult: Boolean,
    val wgs84Lng: Double?,
    val wgs84Lat: Double?,
    val bd09Lng: Double?,
    val bd09Lat: Double?,
    val timestampMillis: Long
)
