package dev.mucily

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import dev.mucily.core.AppPreferences
import dev.mucily.core.NetworkMonitor
import dev.mucily.data.MusicDatabase
import dev.mucily.data.MusicRepository
import dev.mucily.online.DownloadManager
import dev.mucily.online.YtEngine
import dev.mucily.player.PlayerController

/**
 * Process-wide wiring.
 *
 * The image loader is configured once here instead of per screen: a small
 * memory cache (10% of the heap) plus a bounded disk cache keeps list covers
 * warm without letting artwork grow the heap until Android starts thrashing.
 * Crossfade is off by default; individual callers can still ask for it.
 */
class MucilyApp : Application(), ImageLoaderFactory {

    lateinit var repository: MusicRepository
        private set
    lateinit var preferences: AppPreferences
        private set
    lateinit var network: NetworkMonitor
        private set
    lateinit var player: PlayerController
        private set
    lateinit var ytEngine: YtEngine
        private set
    lateinit var downloads: DownloadManager
        private set

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .crossfade(false)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.10)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(64L * 1024 * 1024)
                .build()
        }
        .build()

    override fun onCreate() {
        super.onCreate()
        repository = MusicRepository(this, MusicDatabase.build(this))
        preferences = AppPreferences(this)
        network = NetworkMonitor(this)
        player = PlayerController.get(this)
        ytEngine = YtEngine(this)
        downloads = DownloadManager(this, repository, ytEngine, network)
    }
}
