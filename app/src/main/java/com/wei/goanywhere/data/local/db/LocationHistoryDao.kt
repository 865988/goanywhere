package com.wei.goanywhere.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationHistoryDao {

    @Query("SELECT * FROM location_history ORDER BY isPinned DESC, pinnedAtMillis DESC, timestampMillis DESC")
    fun observeAll(): Flow<List<LocationHistoryEntity>>

    @Query(
        """
        SELECT * FROM location_history
        WHERE name LIKE '%' || :query || '%'
        ORDER BY isPinned DESC, pinnedAtMillis DESC, timestampMillis DESC
        """
    )
    fun search(query: String): Flow<List<LocationHistoryEntity>>

    @Query("SELECT * FROM location_history WHERE wgs84Lng = :wgs84Lng AND wgs84Lat = :wgs84Lat LIMIT 1")
    suspend fun findByCoordinate(wgs84Lng: Double, wgs84Lat: Double): LocationHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocationHistoryEntity)

    @Query("UPDATE location_history SET name = :newName WHERE id = :id")
    suspend fun rename(id: Long, newName: String)

    @Query("UPDATE location_history SET isPinned = :pinned, pinnedAtMillis = :pinnedAtMillis WHERE id = :id")
    suspend fun updatePin(id: Long, pinned: Boolean, pinnedAtMillis: Long)

    @Query("DELETE FROM location_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM location_history")
    suspend fun deleteAll()

    @Query("DELETE FROM location_history WHERE isPinned = 0 AND timestampMillis < :cutoffMillis")
    suspend fun deleteExpiredUnpinned(cutoffMillis: Long)
}
