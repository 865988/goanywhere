package com.wei.goanywhere.core.util

import com.wei.goanywhere.data.local.db.LocationHistoryEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class HistoryBackupPayload(
    val version: Int = 1,
    val items: List<HistoryBackupItem>
)

@Serializable
data class HistoryBackupItem(
    val name: String,
    val wgs84Lng: Double,
    val wgs84Lat: Double,
    val bd09Lng: Double,
    val bd09Lat: Double,
    val timestampMillis: Long,
    val isPinned: Boolean = false,
    val pinnedAtMillis: Long = 0L
)

object HistoryBackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun exportJson(entities: List<LocationHistoryEntity>): String {
        val payload = HistoryBackupPayload(
            items = entities.map {
                HistoryBackupItem(
                    name = it.name,
                    wgs84Lng = it.wgs84Lng,
                    wgs84Lat = it.wgs84Lat,
                    bd09Lng = it.bd09Lng,
                    bd09Lat = it.bd09Lat,
                    timestampMillis = it.timestampMillis,
                    isPinned = it.isPinned,
                    pinnedAtMillis = it.pinnedAtMillis
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun importJson(rawJson: String): List<LocationHistoryEntity> {
        if (rawJson.isBlank()) return emptyList()
        val payload = json.decodeFromString<HistoryBackupPayload>(rawJson)
        return payload.items
            .filter {
                it.wgs84Lng in -180.0..180.0 &&
                    it.wgs84Lat in -90.0..90.0 &&
                    it.bd09Lng in -180.0..180.0 &&
                    it.bd09Lat in -90.0..90.0
            }
            .map {
                LocationHistoryEntity(
                    name = it.name.ifBlank { "地图位置" },
                    wgs84Lng = it.wgs84Lng,
                    wgs84Lat = it.wgs84Lat,
                    bd09Lng = it.bd09Lng,
                    bd09Lat = it.bd09Lat,
                    timestampMillis = it.timestampMillis,
                    isPinned = it.isPinned,
                    pinnedAtMillis = it.pinnedAtMillis
                )
            }
    }
}
