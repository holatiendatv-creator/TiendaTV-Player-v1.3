package com.tiendatv.player

import android.app.ActivityManager
import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.imageLoader
import com.tiendatv.player.data.network.ActorSearchClient
import com.tiendatv.player.data.network.TmdbBackdropClient
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.tiendatv.player.data.local.SettingsDataStore
import com.tiendatv.player.data.local.TiendaTvDatabase
import com.tiendatv.player.data.network.NetworkModule
import com.tiendatv.player.data.repository.CatalogRepository
import com.tiendatv.player.util.CrashReporter
import okhttp3.Dispatcher
import java.io.File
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
        CrashReporter.install(this)
        database = TiendaTvDatabase.getInstance(this)
        settingsStore = SettingsDataStore(this)
        repository = CatalogRepository(database)
        cleanupStaleUpdateApks()
    }

    /**
     * Reclaims Firestick / Android TV storage automatically by deleting leftover
     * self-update .apk files left in cacheDir/updates/ after an update finishes.
     */
    private fun cleanupStaleUpdateApks() {
        val updatesDir = File(cacheDir, "updates")
        Thread {
            runCatching {
                if (updatesDir.exists() && updatesDir.isDirectory) {
                    updatesDir.listFiles()?.forEach { file ->
                        if (file.isFile && file.name.endsWith(".apk", ignoreCase = true)) {
                            file.delete()
                        }
                    }
                }
            }
        }.apply {
            name = "tiendatv-apk-cleanup"
            isDaemon = true
            start()
        }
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

        // Cap poster disk cache to 48 MB on Firesticks / low-storage TV sticks (memoryClass <= 384 MB)
        val memClassMb = (getSystemService(ACTIVITY_SERVICE) as? ActivityManager)?.memoryClass ?: 256
        val diskCacheBytes = if (memClassMb <= 384) {
            48L * 1024L * 1024L
        } else {
            100L * 1024L * 1024L
        }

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
                    .maxSizeBytes(diskCacheBytes)
                    .build()
            }
            .crossfade(140)
            .build()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_UI_HIDDEN) {
            runCatching { imageLoader.memoryCache?.clear() }
            TmdbBackdropClient.clearCache()
            ActorSearchClient.clearCache()
            if (::repository.isInitialized) {
                repository.trimMemoryCaches()
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { imageLoader.memoryCache?.clear() }
        TmdbBackdropClient.clearCache()
        ActorSearchClient.clearCache()
        if (::repository.isInitialized) {
            repository.trimMemoryCaches()
        }
    }
}
