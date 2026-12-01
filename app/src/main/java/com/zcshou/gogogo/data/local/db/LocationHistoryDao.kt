package com.zcshou.gogogo.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationHistoryDao {

    @Query("SELECT * FROM location_history ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<LocationHistoryEntity>>

    @Query(
        """
        SELECT * FROM location_history
        WHERE name LIKE '%' || :query || '%'
        ORDER BY timestampMillis DESC
        """
    )
    fun search(query: String): Flow<List<LocationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocationHistoryEntity)

    @Query("UPDATE location_history SET name = :newName WHERE id = :id")
    suspend fun rename(id: Long, newName: String)

    @Query("DELETE FROM location_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM location_history")
    suspend fun deleteAll()

    @Query("DELETE FROM location_history WHERE timestampMillis < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long)
}
