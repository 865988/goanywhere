package com.wei.goanywhere.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.wei.goanywhere.data.local.db.GoDatabase
import com.wei.goanywhere.data.local.db.LocationHistoryDao
import com.wei.goanywhere.data.local.db.SearchHistoryDao
import com.wei.goanywhere.data.remote.BaiduGeocodingApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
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
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideLocationHistoryDao(db: GoDatabase): LocationHistoryDao = db.locationHistoryDao()

    @Provides
    fun provideSearchHistoryDao(db: GoDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideBaiduGeocodingApi(
        okHttpClient: OkHttpClient,
        json: Json
    ): BaiduGeocodingApi =
        Retrofit.Builder()
            .baseUrl("https://api.map.baidu.com/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BaiduGeocodingApi::class.java)
}
