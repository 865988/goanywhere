package com.wei.goanywhere.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LocationHistoryEntity::class,
        SearchHistoryEntity::class,
        SavedRouteEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GoDatabase : RoomDatabase() {
    abstract fun locationHistoryDao(): LocationHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun savedRouteDao(): SavedRouteDao

    companion object {
        const val DB_NAME = "gogogo.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_routes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `waypoints_serialized` TEXT NOT NULL,
                        `waypoint_count` INTEGER NOT NULL,
                        `distance_meters` REAL NOT NULL,
                        `timestamp_millis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
