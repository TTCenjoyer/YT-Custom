package pl.ttc.spokojny

import android.app.Application
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class ClientApplication : Application() {
    lateinit var preferences: PreferenceStore
        private set
    lateinit var repository: YoutubeRepository
        private set
    lateinit var updater: AppUpdater
        private set
    lateinit var account: YouTubeAccount
        private set

    override fun onCreate() {
        super.onCreate()
        val downloader = OkDownloader()
        NewPipe.init(downloader, Localization("pl", "PL"), ContentCountry("PL"))
        preferences = PreferenceStore(this)
        account = YouTubeAccount(this)
        repository = YoutubeRepository(downloader, preferences)
        updater = AppUpdater(this)
        updater.start()
    }
}
