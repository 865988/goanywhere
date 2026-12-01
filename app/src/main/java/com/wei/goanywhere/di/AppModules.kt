package com.wei.goanywhere.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.wei.goanywhere.data.local.db.GoDatabase
import com.wei.goanywhere.data.local.db.LocationHistoryDao
import com.wei.goanywhere.data.local.db.SavedRouteDao
import com.wei.goanywhere.data.local.db.SearchHistoryDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "gogogo_settings"
)

@Module
@InstallIn(SingletonComponent::class)
object AppModules {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GoDatabase =
        Room.databaseBuilder(context, GoDatabase::class.java, GoDatabase.DB_NAME)
            .addMigrations(GoDatabase.MIGRATION_1_2)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideLocationHistoryDao(db: GoDatabase): LocationHistoryDao = db.locationHistoryDao()

    @Provides
    fun provideSearchHistoryDao(db: GoDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun provideSavedRouteDao(db: GoDatabase): SavedRouteDao = db.savedRouteDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore
}
