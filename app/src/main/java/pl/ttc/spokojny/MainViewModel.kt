package pl.ttc.spokojny

import android.app.Application
import android.content.ComponentName
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScreenState(
    val preferences: Preferences = Preferences(),
    val tab: String = "home",
    val query: String = "",
    val clips: List<Clip> = emptyList(),
    val busy: Boolean = false,
    val hasMore: Boolean = false,
    val privateSession: Boolean = false,
    val currentPrivate: Boolean = false,
    val current: Clip? = null,
    val showPlayer: Boolean = false,
    val playing: Boolean = false,
    val loadingPlayer: Boolean = false,
    val position: Long = 0,
    val duration: Long = 0,
    val message: String? = null,
    val libraryKind: String = "saved",
    val accountItems: List<AccountItem> = emptyList(),
    val accountNext: String = "",
    val accountBusy: Boolean = false,
    val accountTitle: String = "",
    val accountId: String = "",
    val pinnedPlaylistItems: Map<String, AccountItem> = emptyMap(),
    val returnToMusicHome: Boolean = false,
    val searchPlaylists: Boolean = false,
    val searchAll: Boolean = BuildConfig.MUSIC,
    val playlistHits: List<PlaylistHit> = emptyList(),
    val playlistTitle: String = "",
    val playlistUpcoming: List<Clip> = emptyList(),
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ClientApplication
    private val mutable = MutableStateFlow(ScreenState(preferences = app.preferences.state.value))
    val state = mutable.asStateFlow()
    val controller = MutableStateFlow<MediaController?>(null)
    val accountStatus = app.account.state
    private var accountJob: Job? = null
    private var pinnedPlaylistJob: Job? = null
    private var musicSettingsBackTab = "home"
    private var activityVisible = true
    private var browseJob: Job? = null
    private var inspectJob: Job? = null
    private var raw = emptyList<Clip>()
    private var batch: SearchBatch? = null
    private var playlistBatch: PlaylistSearchBatch? = null
    private var playlistPageJob: Job? = null
    private val playlistTracks = mutableListOf<Clip>()
    private var playlistNextIndex = 0
    private var playlistPrivate = false
    private var requested: Clip? = null
    private val controllerFuture = MediaController.Builder(application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)))
        .setListener(object : MediaController.Listener {
            override fun onCustomCommand(
                controller: MediaController,
                command: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                if (command.customAction == "pl.ttc.spokojny.PLAYBACK_ERROR") {
                    mutable.update { it.copy(loadingPlayer = false, message = args.getString("message")) }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        })
        .buildAsync()

    init {
        controllerFuture.addListener({
            runCatching {
                controller.value = controllerFuture.get().also { player ->
                    player.addListener(object : Player.Listener {
                        override fun onEvents(player: Player, events: Player.Events) {
                            updatePlayback()
                            fillPlaylistQueue(controller.value)
                            if (player.playbackState == Player.STATE_ENDED && player.hasNextMediaItem() &&
                                player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("playlist") == true) {
                                player.seekToNextMediaItem()
                                player.prepare()
                                player.play()
                            }
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            mutable.update { it.copy(loadingPlayer = false,
                                message = "Nie udało się odtworzyć strumienia. Użyj „Ponów”.") }
                        }
                    })
                }
                setVideoVisible(activityVisible)
                updatePlayback()
            }.onFailure {
                mutable.update { it.copy(message = "Nie udało się uruchomić odtwarzacza.") }
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(application))
        viewModelScope.launch {
            app.account.state.collect { status ->
                if (!status.connected) {
                    accountJob?.cancel()
                    pinnedPlaylistJob?.cancel()
                    mutable.update { it.copy(accountItems = emptyList(), accountNext = "", accountBusy = false,
                        pinnedPlaylistItems = emptyMap()) }
                } else {
                    val screen = state.value
                    if (screen.libraryKind != "saved") {
                        loadAccount(screen.libraryKind, screen.accountId, screen.accountTitle)
                    }
                    if (BuildConfig.MUSIC) refreshPinnedPlaylists()
                }
            }
        }
        viewModelScope.launch {
            app.preferences.state.collect { prefs ->
                mutable.update { it.copy(preferences = prefs) }
                renderResults()
            }
        }
        viewModelScope.launch {
            while (true) {
                controller.value?.let { player ->
                    mutable.update { it.copy(position = player.currentPosition.coerceAtLeast(0),
                        duration = player.duration.coerceAtLeast(0)) }
                }
                delay(500)
            }
        }
        home()
    }

    private fun updatePlayback() {
        val player = controller.value ?: return
        val clip = player.currentMediaItem?.clip()
        mutable.update { old ->
            old.copy(
                current = clip ?: old.current,
                playing = player.isPlaying,
                loadingPlayer = player.playbackState == Player.STATE_BUFFERING,
                currentPrivate = player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("private") == true ||
                    (old.current?.id == clip?.id && old.currentPrivate),
                playlistTitle = if (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("playlist") == true)
                    old.playlistTitle else "",
                playlistUpcoming = if (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("playlist") == true)
                    playlistTracks.drop(player.currentMediaItemIndex + 1).take(20) else emptyList(),
            )
        }
    }

    fun setVideoVisible(visible: Boolean) {
        activityVisible = visible
        command(VIDEO_VISIBLE, Bundle().apply { putBoolean("visible", visible) })
    }

    fun query(text: String) = mutable.update { it.copy(query = text) }
    fun searchMode(playlists: Boolean, all: Boolean = false) {
        browseJob?.cancel()
        batch = null
        playlistBatch = null
        mutable.update { it.copy(searchPlaylists = playlists, searchAll = all && BuildConfig.MUSIC,
            clips = emptyList(), playlistHits = emptyList(), hasMore = false, busy = false) }
        if (BuildConfig.MUSIC && state.value.query.isNotBlank()) search()
    }
    fun togglePrivate() = mutable.update { it.copy(privateSession = !it.privateSession) }
    fun clearMessage() = mutable.update { it.copy(message = null) }
    fun showPlayer(show: Boolean) = mutable.update { it.copy(showPlayer = show) }

    fun tab(tab: String) {
        if (BuildConfig.MUSIC && tab == "settings" && state.value.tab != "settings") {
            musicSettingsBackTab = state.value.tab
        }
        if (tab == "home") home()
        else mutable.update { it.copy(tab = tab) }
    }

    fun closeMusicSettings() = tab(musicSettingsBackTab)

    fun library(kind: String) {
        accountJob?.cancel()
        mutable.update { it.copy(libraryKind = kind, accountId = "", accountTitle = "",
            accountItems = emptyList(), accountNext = "", accountBusy = false, returnToMusicHome = false) }
        if (kind != "saved") loadAccount(kind)
    }

    fun openAccountItem(item: AccountItem) {
        when (state.value.libraryKind) {
            "subscriptions" -> loadAccount("channel", item.id, item.title)
            "playlists" -> loadAccount("playlist", item.id, item.title)
            else -> play(item.clip())
        }
    }

    fun playAccountPlaylistItem(item: AccountItem) {
        val screen = state.value
        if (screen.libraryKind != "playlist") { play(item.clip()); return }
        val index = screen.accountItems.indexOfFirst { it.id == item.id }
        if (index < 0) return
        val clips = screen.accountItems.drop(index).map(AccountItem::clip)
        playlistPageJob?.cancel()
        beginPlaylist(clips, screen.accountTitle)
        val playlistId = screen.accountId
        var next = screen.accountNext
        playlistPageJob = viewModelScope.launch {
            val seen = mutableSetOf<String>()
            while (next.isNotBlank() && seen.add(next) && playlistTracks.size < 500) {
                val page = try { app.account.load("playlist", playlistId, next) }
                    catch (error: Exception) {
                        if (error is CancellationException) throw error
                        mutable.update { it.copy(message = error.message ?: "Nie udało się wczytać dalszej części playlisty.") }
                        return@launch
                    }
                playlistTracks.addAll(page.items.take(500 - playlistTracks.size).map(AccountItem::clip))
                next = page.next
                updatePlayback()
                fillPlaylistQueue(controller.value)
            }
        }
    }

    fun playPublicPlaylist(hit: PlaylistHit) = playPublicPlaylistUrl(hit.url, hit.title)

    fun playPublicPlaylistUrl(url: String, title: String = "Playlista") {
        playlistPageJob?.cancel()
        playlistPageJob = viewModelScope.launch {
            mutable.update { it.copy(busy = true) }
            try {
                var page = app.repository.playlist(url)
                val startId = videoId(url)
                val collected = mutableListOf<Clip>()
                val seen = mutableSetOf<String>()
                while (true) {
                    collected.addAll(page.clips.take(500 - collected.size))
                    val nextPage = page.nextPage
                    if (startId == null || collected.any { it.id == startId } ||
                        nextPage == null || !org.schabi.newpipe.extractor.Page.isValid(nextPage) ||
                        collected.size >= 500) break
                    val marker = nextPage.url + nextPage.ids.toString()
                    if (!seen.add(marker)) break
                    page = app.repository.playlist(url, nextPage)
                }
                if (collected.isEmpty()) {
                    mutable.update { it.copy(message = "Ta playlista nie zawiera dostępnych nagrań.") }
                    return@launch
                }
                val initial = if (startId == null) collected else
                    collected.dropWhile { it.id != startId }.ifEmpty { collected }
                beginPlaylist(initial, title)
                var count = collected.size
                while (page.nextPage != null && org.schabi.newpipe.extractor.Page.isValid(page.nextPage) && count < 500) {
                    val marker = page.nextPage!!.url + page.nextPage!!.ids.toString()
                    if (!seen.add(marker)) break
                    page = app.repository.playlist(url, page.nextPage)
                    playlistTracks.addAll(page.clips.take(500 - playlistTracks.size))
                    count += page.clips.size
                    updatePlayback()
                    fillPlaylistQueue(controller.value)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(message = networkMessage(error)) }
            } finally { mutable.update { it.copy(busy = false) } }
        }
    }

    fun accountBack() {
        val screen = state.value
        if (screen.returnToMusicHome) {
            library("saved")
            home()
        } else {
            library(if (screen.libraryKind == "channel") "subscriptions" else "playlists")
        }
    }

    fun openPinnedPlaylist(id: String) {
        val title = state.value.pinnedPlaylistItems[id]?.title.orEmpty().ifBlank { "Playlista" }
        mutable.update { it.copy(tab = "library", returnToMusicHome = true) }
        loadAccount("playlist", id, title)
    }

    fun togglePlaylistPin(item: AccountItem) {
        if (item.id in app.preferences.state.value.pinnedPlaylistIds) {
            removePlaylistPin(item.id)
        } else if (app.account.state.value.connected) {
            app.preferences.update { it.copy(pinnedPlaylistIds = it.pinnedPlaylistIds + item.id) }
            mutable.update { it.copy(pinnedPlaylistItems = it.pinnedPlaylistItems + (item.id to item)) }
        }
    }

    fun removePlaylistPin(id: String) {
        app.preferences.update { it.copy(pinnedPlaylistIds = it.pinnedPlaylistIds - id) }
        mutable.update { it.copy(pinnedPlaylistItems = it.pinnedPlaylistItems - id) }
    }

    fun refreshPinnedPlaylists() {
        val ids = app.preferences.state.value.pinnedPlaylistIds
        if (ids.isEmpty() || !app.account.state.value.connected) return
        pinnedPlaylistJob?.cancel()
        pinnedPlaylistJob = viewModelScope.launch {
            for (group in ids.chunked(50)) {
                val previews = try {
                    app.account.load("playlists", group.joinToString(",")).items
                } catch (error: java.io.IOException) {
                    break
                }
                val activeIds = app.preferences.state.value.pinnedPlaylistIds
                val items = previews.filter { it.id in activeIds }.associateBy { it.id }
                mutable.update { screen ->
                    val title = items[screen.accountId]?.title?.takeIf(String::isNotBlank) ?: screen.accountTitle
                    screen.copy(pinnedPlaylistItems = screen.pinnedPlaylistItems - group.toSet() + items,
                        accountTitle = title)
                }
            }
        }
    }

    fun accountMore() {
        val screen = state.value
        if (screen.accountNext.isNotEmpty() && !screen.accountBusy) {
            loadAccount(screen.libraryKind, screen.accountId, screen.accountTitle, screen.accountNext)
        }
    }

    private fun loadAccount(kind: String, id: String = "", title: String = "", next: String = "") {
        accountJob?.cancel()
        val connected = app.account.state.value.connected
        mutable.update { it.copy(libraryKind = kind, accountId = id, accountTitle = title,
            accountBusy = connected, accountNext = next,
            accountItems = if (next.isEmpty()) emptyList() else it.accountItems) }
        if (!connected) return
        accountJob = viewModelScope.launch {
            try {
                val page = app.account.load(kind, id, next)
                mutable.update { it.copy(accountBusy = false, accountNext = page.next,
                    accountItems = (if (next.isEmpty()) page.items else it.accountItems + page.items).distinctBy { item -> item.id }) }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(accountBusy = false, message = error.message ?: "Nie udało się pobrać biblioteki YouTube.") }
            }
        }
    }

    fun disconnectAccount() {
        app.account.disconnect()
        if (BuildConfig.MUSIC) {
            app.preferences.update { it.copy(pinnedPlaylistIds = emptyList()) }
            if (state.value.returnToMusicHome) library("playlists")
        }
    }

    fun home() {
        browseJob?.cancel()
        inspectJob?.cancel()
        batch = null
        val clearResults = state.value.tab != "home"
        if (clearResults) raw = emptyList()
        mutable.update { it.copy(tab = "home", busy = true, hasMore = false,
            clips = if (clearResults) emptyList() else it.clips) }
        browseJob = viewModelScope.launch {
            val queries = RecommendationEngine.queries(app.preferences.state.value)
            if (queries.isEmpty()) {
                raw = emptyList()
                mutable.update { it.copy(busy = false, clips = emptyList(),
                    message = "Wyszukaj coś, aby zacząć. Zainteresowania możesz dodać później w ustawieniach.") }
                return@launch
            }
            val results = queries.take(4).map { query ->
                async { runCatching { app.repository.search(query).clips }.getOrElse {
                    if (it is CancellationException) throw it
                    emptyList()
                } }
            }.awaitAll().flatten()
            raw = results.distinctBy { it.id }
            mutable.update { it.copy(busy = false, message = if (raw.isEmpty())
                "Brak wyników. Sprawdź połączenie lub zmień zainteresowania." else null) }
            renderResults()
            inspectResults(raw)
        }
    }

    fun startVideoSearch() {
        browseJob?.cancel()
        inspectJob?.cancel()
        batch = null
        playlistBatch = null
        raw = emptyList()
        mutable.update { it.copy(tab = "search", busy = false, clips = emptyList(),
            playlistHits = emptyList(), hasMore = false) }
    }

    fun search() {
        val query = state.value.query.trim().take(300)
        if (query.isBlank()) return
        playlistId(query)?.let { playPublicPlaylistUrl(query); return }
        videoId(query)?.let { id ->
            play(Clip(id, "Otwieranie linku…", "", "", ""))
            return
        }
        browseJob?.cancel()
        inspectJob?.cancel()
        raw = emptyList()
        batch = null
        playlistBatch = null
        mutable.update { it.copy(tab = "search", busy = true, clips = emptyList(),
            playlistHits = emptyList(), hasMore = false) }
        browseJob = viewModelScope.launch {
            try {
                if (BuildConfig.MUSIC && state.value.searchAll) {
                    val playlists = async { searchResult { app.repository.searchPlaylists(query) } }
                    val songs = async { searchResult { app.repository.search(query) } }
                    val playlistResult = playlists.await()
                    val songResult = songs.await()
                    if (playlistResult.isFailure && songResult.isFailure) {
                        throw songResult.exceptionOrNull() ?: playlistResult.exceptionOrNull()!!
                    }
                    batch = songResult.getOrNull()
                    raw = batch?.clips.orEmpty()
                    val topPlaylist = playlistResult.getOrNull()?.playlists?.let { bestMusicPlaylist(query, it) }
                    mutable.update { it.copy(busy = false, playlistHits = listOfNotNull(topPlaylist),
                        hasMore = batch?.nextPage?.let(org.schabi.newpipe.extractor.Page::isValid) == true,
                        message = playlistResult.exceptionOrNull()?.let(::networkMessage)
                            ?: songResult.exceptionOrNull()?.let(::networkMessage)) }
                    renderResults()
                    inspectResults(raw)
                } else if (state.value.searchPlaylists) {
                    val result = app.repository.searchPlaylists(query)
                    playlistBatch = result
                    mutable.update { it.copy(busy = false, playlistHits = result.playlists,
                        hasMore = org.schabi.newpipe.extractor.Page.isValid(result.nextPage)) }
                } else {
                    val result = app.repository.search(query)
                    batch = result
                    raw = result.clips
                    mutable.update { it.copy(busy = false, hasMore = org.schabi.newpipe.extractor.Page.isValid(result.nextPage)) }
                    renderResults()
                    inspectResults(raw)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(busy = false, message = networkMessage(error)) }
            }
        }
    }

    fun more() {
        val previous = batch
        val previousPlaylists = playlistBatch
        if (previous == null && previousPlaylists == null) return
        if (state.value.busy || !state.value.hasMore) return
        mutable.update { it.copy(busy = true) }
        browseJob = viewModelScope.launch {
            try {
                if (previousPlaylists != null) {
                    val result = app.repository.searchPlaylists(previousPlaylists.query.searchString, previousPlaylists)
                    playlistBatch = result
                    mutable.update { it.copy(busy = false,
                        playlistHits = (it.playlistHits + result.playlists).distinctBy(PlaylistHit::id),
                        hasMore = org.schabi.newpipe.extractor.Page.isValid(result.nextPage)) }
                } else if (previous != null) {
                    val result = app.repository.search(previous.query.searchString, previous)
                    batch = result
                    raw = (raw + result.clips).distinctBy { it.id }
                    mutable.update { it.copy(busy = false, hasMore = org.schabi.newpipe.extractor.Page.isValid(result.nextPage)) }
                    renderResults()
                    inspectResults(result.clips)
                }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                mutable.update { it.copy(busy = false, message = networkMessage(error)) }
            }
        }
    }

    private fun renderResults() {
        mutable.update { screen ->
            val clips = if (screen.tab == "home") RecommendationEngine.rank(raw, screen.preferences)
            else raw.filter { RecommendationEngine.visible(it, screen.preferences) }
            screen.copy(clips = clips)
        }
    }

    private fun inspectResults(clips: List<Clip>) {
        inspectJob?.cancel()
        if (!state.value.preferences.hideAi && !state.value.preferences.blockSmallAi) return
        inspectJob = viewModelScope.launch {
            for (part in clips.take(20).chunked(2)) {
                val updated = part.map { clip -> async { app.repository.inspect(clip) } }.awaitAll()
                val byId = updated.associateBy { it.id }
                raw = raw.map { byId[it.id] ?: it }
                renderResults()
            }
        }
    }

    suspend fun videoSuggestions(clip: Clip): List<Clip> =
        app.repository.related(clip.url).filterNot { it.id == clip.id }.distinctBy(Clip::id)

    suspend fun videoChannel(url: String): VideoChannel = app.repository.channel(url)

    suspend fun videoChannelAvatar(url: String): String = app.repository.channelAvatar(url)

    suspend fun channelSubscriptionId(channelId: String): String =
        app.account.subscriptionId(channelId)

    fun play(clip: Clip, queue: Boolean = false, once: Boolean = false, fromPlaylist: Boolean = false) {
        val player = controller.value
        if (player == null) {
            mutable.update { it.copy(message = "Odtwarzacz jeszcze się uruchamia. Spróbuj za chwilę.") }
            return
        }
        if (!queue && !fromPlaylist) {
            playlistPageJob?.cancel()
            playlistTracks.clear()
            playlistNextIndex = 0
            mutable.update { it.copy(playlistTitle = "", playlistUpcoming = emptyList()) }
        }
        requested = clip
        val privatePlayback = once || state.value.privateSession
        val item = clip.mediaItem(privatePlayback, fromPlaylist)
        if (queue) {
            player.addMediaItem(item)
            mutable.update { it.copy(message = "Dodano do kolejki.") }
        } else {
            mutable.update { it.copy(current = clip, currentPrivate = privatePlayback,
                showPlayer = true, loadingPlayer = true, position = 0, duration = 0) }
            player.setMediaItem(item)
            player.prepare()
            player.play()
        }
    }

    private fun beginPlaylist(clips: List<Clip>, title: String) {
        if (clips.isEmpty()) return
        playlistTracks.clear()
        playlistTracks.addAll(clips.take(500))
        playlistNextIndex = 1
        playlistPrivate = state.value.privateSession
        mutable.update { it.copy(playlistTitle = title, playlistUpcoming = playlistTracks.drop(1).take(20)) }
        play(clips.first(), fromPlaylist = true)
        fillPlaylistQueue(controller.value)
    }

    private fun fillPlaylistQueue(player: MediaController?) {
        if (player == null || playlistTracks.isEmpty() || player.currentMediaItem?.mediaMetadata
                ?.extras?.getBoolean("playlist") != true) return
        while (playlistNextIndex < playlistTracks.size &&
            player.currentMediaItemIndex + 3 > playlistNextIndex) {
            val clip = playlistTracks[playlistNextIndex++]
            player.addMediaItem(clip.mediaItem(playlistPrivate, playlist = true))
        }
    }

    fun playRandom() {
        val screen = state.value
        val currentId = screen.current?.id
        val clip = screen.clips.filter { it.id != currentId }.randomOrNull()
            ?: (screen.preferences.saved + screen.preferences.history.map(WatchEntry::clip))
                .distinctBy(Clip::id)
                .filter { it.id != currentId && RecommendationEngine.visible(it, screen.preferences) }
                .randomOrNull()
        if (clip != null) {
            play(clip)
        } else {
            val message = if (screen.busy) "Poczekaj, aż wczytają się polecane utwory."
                else "Brak innych utworów do wylosowania."
            mutable.update { it.copy(message = message) }
        }
    }

    fun retry() {
        val screen = state.value
        (screen.current ?: requested)?.let { play(it, once = !BuildConfig.MUSIC && screen.currentPrivate) }
    }

    fun previousVideo() {
        controller.value?.seekToPrevious()
    }

    fun dismissVideo() {
        controller.value?.let { player ->
            player.pause()
            player.clearMediaItems()
        }
        requested = null
        mutable.update { it.copy(current = null, currentPrivate = false, showPlayer = false,
            playing = false, loadingPlayer = false, position = 0, duration = 0) }
    }

    fun openLink(value: String) {
        playlistId(value)?.let { playPublicPlaylistUrl(value); return }
        videoId(value)?.let { play(Clip(it, "Otwieranie linku…", "", "", "")) }
    }

    fun playPause() {
        controller.value?.let { player -> if (player.isPlaying) player.pause() else player.play() }
    }

    fun seek(position: Long) { controller.value?.seekTo(position) }
    fun next() = command(NEXT_RECOMMENDED)

    fun excludeCurrent() {
        command(PRIVATE_CURRENT)
        mutable.update { it.copy(currentPrivate = true, message = "To odtworzenie pominięto w uczeniu poleceń.") }
    }

    private fun command(action: String, arguments: Bundle = Bundle.EMPTY) {
        controller.value?.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), arguments)
    }

    fun save(clip: Clip) = app.preferences.update { prefs ->
        prefs.copy(saved = if (prefs.saved.any { it.id == clip.id }) prefs.saved.filterNot { it.id == clip.id }
        else (listOf(clip) + prefs.saved).take(300))
    }

    fun follow(clip: Clip) = app.preferences.update { prefs ->
        prefs.copy(followed = if (clip.channelKey in prefs.followed) prefs.followed - clip.channelKey
        else prefs.followed + (clip.channelKey to clip.channel))
    }

    fun block(clip: Clip) {
        app.preferences.block(clip)
        mutable.update { it.copy(message = "Kanał wyłączono z lokalnych poleceń.") }
    }

    fun allowShorts(clip: Clip) = app.preferences.update {
        it.copy(shortChannels = it.shortChannels + clip.channelKey)
    }

    fun preferences(change: (Preferences) -> Preferences) = app.preferences.update(change)

    override fun onCleared() {
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }
}

fun networkMessage(error: Throwable): String {
    val text = error.message.orEmpty().lowercase()
    return when {
        "captcha" in text || "bot" in text || "sign in" in text ->
            "YouTube ograniczył dostęp. Spróbuj później albo wybierz inne nagranie."
        error is java.net.UnknownHostException -> "Brak połączenia z internetem."
        else -> "Nie udało się pobrać danych YouTube. Spróbuj ponownie."
    }
}

private suspend fun <T> searchResult(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (error: Exception) {
    if (error is CancellationException) throw error
    Result.failure(error)
}
