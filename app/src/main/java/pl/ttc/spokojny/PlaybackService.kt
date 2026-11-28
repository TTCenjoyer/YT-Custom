package pl.ttc.spokojny

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

const val PRIVATE_CURRENT = "pl.ttc.spokojny.PRIVATE_CURRENT"
const val NEXT_RECOMMENDED = "pl.ttc.spokojny.NEXT_RECOMMENDED"
const val VIDEO_VISIBLE = "pl.ttc.spokojny.VIDEO_VISIBLE"

fun Clip.mediaItem(privateSession: Boolean, playlist: Boolean = false): MediaItem = MediaItem.Builder()
    .setMediaId(url)
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(url)).build())
    .setMediaMetadata(MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(channel)
        .setArtworkUri(thumbnail.takeIf { it.isNotBlank() }?.let(Uri::parse))
        .setExtras(Bundle().apply {
            putString("clip", json().toString())
            putBoolean("private", privateSession)
            putBoolean("playlist", playlist)
        })
        .build())
    .build()

fun MediaItem.clip(): Clip? = runCatching {
    mediaMetadata.extras?.getString("clip")?.let { JSONObject(it).toClip() }
}.getOrNull()

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val app get() = application as ClientApplication
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val generation = AtomicLong()
    private val resolveMutex = Mutex()
    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private val privateIds = mutableSetOf<String>()
    private val recorded = mutableSetOf<String>()
    private val played = linkedSetOf<String>()
    private val handler = Handler(Looper.getMainLooper())

    private val progress = object : Runnable {
        override fun run() {
            val item = player.currentMediaItem
            val clip = item?.clip()
            val private = item?.mediaMetadata?.extras?.getBoolean("private") == true ||
                item?.mediaId in privateIds
            val threshold = if (clip != null && clip.duration > 0) {
                (clip.duration * 500).coerceIn(5_000L, 30_000L)
            } else 30_000L
            if (player.isPlaying && clip != null && !private &&
                player.currentPosition >= threshold && recorded.add(item.mediaId)) {
                app.preferences.record(clip)
            }
            handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val dataSource = DefaultHttpDataSource.Factory()
            .setUserAgent(OkDownloader.USER_AGENT)
            .setDefaultRequestProperties(mapOf("Referer" to "https://www.youtube.com/"))
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(25_000)
            .setAllowCrossProtocolRedirects(true)
        val sources = MergedSourceFactory(DefaultMediaSourceFactory(dataSource))
        player = ExoPlayer.Builder(this).setMediaSourceFactory(sources).build().apply {
            setAudioAttributes(AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_NETWORK)
            trackSelectionParameters = trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, BuildConfig.MUSIC).build()
            addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    generation.incrementAndGet()
                    mediaItem?.mediaId?.let {
                        played.add(it)
                        if (played.size > 100) played.remove(played.first())
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && app.preferences.state.value.autoplay &&
                        player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("playlist") != true &&
                        !hasNextMediaItem()) nextRecommended()
                }
            })
        }
        val launch = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player)
            .setSessionActivity(launch)
            .setCallback(SessionCallbacks())
            .build()
        handler.post(progress)
    }

    private inner class SessionCallbacks : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
            if (controller.packageName == packageName) {
                listOf(PRIVATE_CURRENT, NEXT_RECOMMENDED, VIDEO_VISIBLE).forEach {
                    commands.add(SessionCommand(it, Bundle.EMPTY))
                }
            }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build()).build()
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            generation.incrementAndGet()
            val result = SettableFuture.create<List<MediaItem>>()
            val job = scope.launch {
                try {
                    val resolved = resolveMutex.withLock {
                        mediaItems.map { item ->
                            val original = item.clip()
                            val uri = item.requestMetadata.mediaUri?.toString() ?: item.mediaId
                            val streams = app.repository.resolve(uri, original?.sourceQuery.orEmpty())
                            streams.clip.mediaItem(item.mediaMetadata.extras?.getBoolean("private") == true,
                                item.mediaMetadata.extras?.getBoolean("playlist") == true)
                                .buildUpon()
                                .setUri(streams.primaryUrl)
                                .setMimeType(streams.primaryMime)
                                .setTag(streams)
                                .build()
                        }
                    }
                    result.set(resolved)
                } catch (error: Exception) {
                    withContext(Dispatchers.Main) {
                        mediaSession.broadcastCustomCommand(
                            SessionCommand("pl.ttc.spokojny.PLAYBACK_ERROR", Bundle.EMPTY),
                            Bundle().apply { putString("message", networkMessage(error)) },
                        )
                    }
                    result.setException(error)
                }
            }
            result.addListener({ if (result.isCancelled) job.cancel() }, Runnable::run)
            return result
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                PRIVATE_CURRENT -> player.currentMediaItem?.let { item ->
                    privateIds.add(item.mediaId)
                    item.clip()?.let { app.preferences.forget(it.id) }
                }
                VIDEO_VISIBLE -> {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, BuildConfig.MUSIC || !args.getBoolean("visible")).build()
                }
                NEXT_RECOMMENDED -> {
                    if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                    else if (player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("playlist") != true)
                        nextRecommended()
                }
                else -> return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private fun nextRecommended() {
        val current = player.currentMediaItem ?: return
        val request = generation.incrementAndGet()
        val settings = app.preferences.state.value
        val private = current.mediaMetadata.extras?.getBoolean("private") == true || current.mediaId in privateIds
        val alreadyPlayed = played.toSet()
        scope.launch {
            try {
                val candidates = app.repository.related(current.mediaId)
                val next = RecommendationEngine.rank(candidates, settings)
                    .firstOrNull { it.url !in alreadyPlayed } ?: return@launch
                val streams = app.repository.resolve(next.url, current.clip()?.sourceQuery.orEmpty())
                if (!RecommendationEngine.visible(streams.clip, app.preferences.state.value)) return@launch
                withContext(Dispatchers.Main) {
                    if (generation.get() != request) return@withContext
                    val item = streams.clip.mediaItem(private).buildUpon()
                        .setUri(streams.primaryUrl).setMimeType(streams.primaryMime).setTag(streams).build()
                    player.setMediaItem(item)
                    player.prepare()
                    player.play()
                }
            } catch (_: Exception) {
                // The finished item remains available for replay when radio cannot find another stream.
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(progress)
        scope.cancel()
        session?.release()
        player.release()
        super.onDestroy()
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class MergedSourceFactory(private val base: DefaultMediaSourceFactory) : MediaSource.Factory {
    override fun setDrmSessionManagerProvider(provider: DrmSessionManagerProvider): MediaSource.Factory = apply {
        base.setDrmSessionManagerProvider(provider)
    }

    override fun setLoadErrorHandlingPolicy(policy: LoadErrorHandlingPolicy): MediaSource.Factory = apply {
        base.setLoadErrorHandlingPolicy(policy)
    }

    override fun getSupportedTypes(): IntArray = base.supportedTypes

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val streams = mediaItem.localConfiguration?.tag as? ResolvedPlayback
            ?: return base.createMediaSource(mediaItem)
        val primary = base.createMediaSource(mediaItem)
        val audio = streams.audioUrl ?: return primary
        val secondary = MediaItem.Builder().setUri(audio).setMimeType(streams.audioMime).build()
        return MergingMediaSource(primary, base.createMediaSource(secondary))
    }
}
