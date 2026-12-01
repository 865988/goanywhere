package com.wei.goanywhere.data.repository

import com.wei.goanywhere.core.model.Bd09Point
import com.wei.goanywhere.data.local.db.SavedRouteDao
import com.wei.goanywhere.data.local.db.SavedRouteEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SavedRouteRepository @Inject constructor(
    private val dao: SavedRouteDao
) {
    fun observeAll(): Flow<List<SavedRouteEntity>> = dao.observeAll()

    suspend fun saveRoute(
        name: String,
        waypoints: List<Bd09Point>,
        distanceMeters: Double
    ): Long {
        val cleanName = name.trim().ifBlank { "未命名路线" }
        return dao.insert(
            SavedRouteEntity(
                name = cleanName,
                waypointsSerialized = SavedRouteEntity.serializeWaypoints(waypoints),
                waypointCount = waypoints.size,
                distanceMeters = distanceMeters,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)
}
