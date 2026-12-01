package com.zcshou.gogogo.data.repository

import com.zcshou.gogogo.core.model.Bd09Point
import com.zcshou.gogogo.core.util.CoordinateConverter
import com.zcshou.gogogo.data.local.db.LocationHistoryDao
import com.zcshou.gogogo.data.local.db.LocationHistoryEntity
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
        dao.upsert(
            LocationHistoryEntity(
                name = name.ifBlank { "地图位置" },
                wgs84Lng = wgs84.longitude,
                wgs84Lat = wgs84.latitude,
                bd09Lng = bd09.longitude,
                bd09Lat = bd09.latitude,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun rename(id: Long, newName: String) {
        if (newName.isNotBlank()) {
            dao.rename(id, newName.trim())
        }
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun purgeExpired(expirationDays: Int) {
        val days = expirationDays.coerceAtLeast(1)
        val cutoffMillis = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        dao.deleteOlderThan(cutoffMillis)
    }
}
