package com.wei.goanywhere.data.repository

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.core.util.CoordinateConverter
import com.wei.goanywhere.data.local.db.SearchHistoryDao
import com.wei.goanywhere.data.local.db.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchHistoryRepository @Inject constructor(
    private val dao: SearchHistoryDao
) {
    fun observeRecent(): Flow<List<SearchHistoryEntity>> = dao.observeRecent()

    suspend fun saveKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        dao.upsert(
            SearchHistoryEntity(
                keyword = trimmed,
                description = "搜索关键字",
                isLocationResult = false,
                wgs84Lng = null,
                wgs84Lat = null,
                bd09Lng = null,
                bd09Lat = null,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveLocationResult(name: String, address: String, bd09: Bd09Point) {
        val wgs84 = CoordinateConverter.bd09ToWgs84(bd09)
        dao.upsert(
            SearchHistoryEntity(
                keyword = name.ifBlank { "地图位置" },
                description = address,
                isLocationResult = true,
                wgs84Lng = wgs84.longitude,
                wgs84Lat = wgs84.latitude,
                bd09Lng = bd09.longitude,
                bd09Lat = bd09.latitude,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()
}
