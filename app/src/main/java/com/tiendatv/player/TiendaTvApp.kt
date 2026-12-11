package com.tiendatv.player

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.tiendatv.player.data.local.SettingsDataStore
import com.tiendatv.player.data.local.TiendaTvDatabase
import com.tiendatv.player.data.network.NetworkModule
import com.tiendatv.player.data.repository.CatalogRepository
import okhttp3.Dispatcher
import java.util.concurrent.TimeUnit

class TiendaTvApp : Application(), ImageLoaderFactory {

    lateinit var database: TiendaTvDatabase
        private set

    lateinit var settingsStore: SettingsDataStore
        private set

    lateinit var repository: CatalogRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = TiendaTvDatabase.getInstance(this)
        settingsStore = SettingsDataStore(this)
        repository = CatalogRepository(database)
    }

    override fun newImageLoader(): ImageLoader {
        // Dedicated OkHttpClient so poster/backdrop downloads never block API, EPG, or Cloud Sync calls
        val imageDispatcher = Dispatcher().apply {
            maxRequests = 48
            maxRequestsPerHost = 12
        }
        val imageClient = NetworkModule.apiClient.newBuilder()
            .dispatcher(imageDispatcher)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(imageClient)
            .allowRgb565(true)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("poster_cache"))
                    .maxSizeBytes(120L * 1024L * 1024L)
                    .build()
            }
            .crossfade(140)
            .build()
    }
}
