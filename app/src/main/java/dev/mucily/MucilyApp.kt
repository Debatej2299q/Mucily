package dev.mucily

import android.app.Application
import dev.mucily.core.AppPreferences
import dev.mucily.core.NetworkMonitor
import dev.mucily.data.MusicDatabase
import dev.mucily.data.MusicRepository
import dev.mucily.online.DownloadManager
import dev.mucily.online.YtEngine
import dev.mucily.player.PlayerController

class MucilyApp : Application() {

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
