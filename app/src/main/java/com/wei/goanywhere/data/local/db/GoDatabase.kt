package com.wei.goanywhere.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        LocationHistoryEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GoDatabase : RoomDatabase() {
    abstract fun locationHistoryDao(): LocationHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val DB_NAME = "gogogo.db"
    }
}
