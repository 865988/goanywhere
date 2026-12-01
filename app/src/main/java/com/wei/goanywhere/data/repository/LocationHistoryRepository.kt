package com.wei.goanywhere.data.repository

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.util.CoordinateConverter
import com.wei.goanywhere.data.local.db.LocationHistoryDao
import com.wei.goanywhere.data.local.db.LocationHistoryEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationHistoryRepository @Inject constructor(
    private val dao: LocationHistoryDao
) {
    fun observeAll(): Flow<List<LocationHistoryEntity>> = dao.observeAll()

    fun search(query: String): Flow<List<LocationHistoryEntity>> =
        if (query.isBlank()) dao.observeAll() else dao.search(query.trim())

    suspend fun saveLocation(name: String, bd09: Bd09Point) {
        val wgs84 = CoordinateConverter.bd09ToWgs84(bd09)
        val existing = dao.findByCoordinate(wgs84.longitude, wgs84.latitude)
        dao.upsert(
            LocationHistoryEntity(
                id = existing?.id ?: 0,
                name = existing?.name?.takeIf { it.isNotBlank() } ?: name.ifBlank { "地图位置" },
                wgs84Lng = wgs84.longitude,
                wgs84Lat = wgs84.latitude,
                bd09Lng = bd09.longitude,
                bd09Lat = bd09.latitude,
                timestampMillis = System.currentTimeMillis(),
                isPinned = existing?.isPinned ?: false,
                pinnedAtMillis = existing?.pinnedAtMillis ?: 0L
            )
        )
    }

    suspend fun rename(id: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            dao.rename(id, trimmed)
        }
    }

    suspend fun togglePin(id: Long, pinned: Boolean) {
        dao.updatePin(
            id = id,
            pinned = pinned,
            pinnedAtMillis = if (pinned) System.currentTimeMillis() else 0L
        )
    }

    suspend fun importEntities(entities: List<LocationHistoryEntity>): Int {
        var count = 0
        for (item in entities) {
            val existing = dao.findByCoordinate(item.wgs84Lng, item.wgs84Lat)
            dao.upsert(
                item.copy(
                    id = existing?.id ?: 0,
                    isPinned = existing?.isPinned == true || item.isPinned,
                    pinnedAtMillis = maxOf(existing?.pinnedAtMillis ?: 0L, item.pinnedAtMillis)
                )
            )
            count++
        }
        return count
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun purgeExpired(expirationDays: Int) {
        val days = expirationDays.coerceAtLeast(1)
        val cutoffMillis = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        dao.deleteExpiredUnpinned(cutoffMillis)
    }
}
