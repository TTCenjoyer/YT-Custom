package pl.ttc.spokojny

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.linkhandler.SearchQueryHandler
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.VideoStream
import java.io.IOException

data class SearchBatch(val clips: List<Clip>, val query: SearchQueryHandler, val nextPage: Page?)

data class ResolvedPlayback(
    val clip: Clip,
    val primaryUrl: String,
    val primaryMime: String?,
    val audioUrl: String? = null,
    val audioMime: String? = null,
)

class YoutubeRepository(downloader: OkDownloader, private val store: PreferenceStore) {
    private val service = ServiceList.YouTube
    private val ai = AiInspector(downloader)
    private val infoCache = LinkedHashMap<String, Pair<Long, StreamInfo>>()

    suspend fun search(query: String, previous: SearchBatch? = null): SearchBatch = withContext(Dispatchers.IO) {
        val handler = previous?.query ?: service.searchQHFactory.fromQuery(
            query, listOf(if (BuildConfig.MUSIC) "music_songs" else "videos"), "",
        )
        if (previous?.nextPage != null && Page.isValid(previous.nextPage)) {
            val page = SearchInfo.getMoreItems(service, handler, previous.nextPage)
            SearchBatch(page.items.filterIsInstance<StreamInfoItem>().mapNotNull { it.toClip(query) }, handler, page.nextPage)
        } else {
            val info = SearchInfo.getInfo(service, handler)
            SearchBatch(info.relatedItems.filterIsInstance<StreamInfoItem>().mapNotNull { it.toClip(query) }, handler, info.nextPage)
        }
    }

    suspend fun inspect(clip: Clip): Clip = withContext(Dispatchers.IO) {
        val facts = runCatching { ai.inspect(clip.id) }.getOrNull() ?: return@withContext clip
        val updated = clip.copy(ai = facts.ai, views = if (facts.views >= 0) facts.views else clip.views)
        if (updated.ai && updated.views in 0 until 100_000 && store.state.value.blockSmallAi) store.block(updated)
        updated
    }

    suspend fun related(url: String): List<Clip> = withContext(Dispatchers.IO) {
        info(url).relatedItems.filterIsInstance<StreamInfoItem>().mapNotNull { it.toClip("") }
    }

    suspend fun resolve(url: String, sourceQuery: String): ResolvedPlayback = withContext(Dispatchers.IO) {
        val id = videoId(url) ?: throw IOException("Wklej poprawny link do filmu YouTube.")
        val info = info("https://www.youtube.com/watch?v=$id")
        val clip = inspect(Clip(
            id, info.name, info.uploaderName, info.uploaderUrl,
            info.thumbnails.maxByOrNull { it.height }?.url.orEmpty(), info.duration, info.viewCount,
            info.isShortFormContent, AiSignals.declared(info.description.content), sourceQuery,
        ))
        val audio = info.audioStreams.filter { it.isUrl && it.content.startsWith("https://") }
            .maxByOrNull { it.averageBitrate.coerceAtMost(160) }
        if (BuildConfig.MUSIC && audio != null) {
            return@withContext ResolvedPlayback(clip, audio.content, audio.format?.mimeType)
        }
        if (info.hlsUrl.isNotBlank()) {
            return@withContext ResolvedPlayback(clip, info.hlsUrl, "application/x-mpegURL")
        }
        val video = (info.videoOnlyStreams + info.videoStreams)
            .filter { it.isUrl && it.content.startsWith("https://") && it.height <= 1080 && (!it.isVideoOnly || audio != null) }
            .maxWithOrNull(compareBy<VideoStream> { it.height }.thenBy { if (it.isVideoOnly) 1 else 0 })
        if (video != null && (!video.isVideoOnly || audio != null)) {
            return@withContext ResolvedPlayback(
                clip, video.content, video.format?.mimeType,
                if (video.isVideoOnly) audio?.content else null,
                if (video.isVideoOnly) audio?.format?.mimeType else null,
            )
        }
        if (audio != null) return@withContext ResolvedPlayback(clip, audio.content, audio.format?.mimeType)
        throw IOException("YouTube nie udostępnił odtwarzalnego strumienia. Spróbuj ponownie później.")
    }

    private fun info(url: String): StreamInfo {
        synchronized(infoCache) {
            infoCache[url]?.takeIf { System.currentTimeMillis() - it.first < 120_000 }?.let { return it.second }
        }
        val result = StreamInfo.getInfo(service, url)
        synchronized(infoCache) {
            if (infoCache.size >= 12) infoCache.remove(infoCache.keys.first())
            infoCache[url] = System.currentTimeMillis() to result
        }
        return result
    }
}

private fun StreamInfoItem.toClip(query: String): Clip? {
    val id = videoId(url) ?: return null
    return Clip(id, name, uploaderName, uploaderUrl.orEmpty(),
        thumbnails.maxByOrNull { it.height }?.url.orEmpty(), duration, viewCount,
        isShortFormContent, AiSignals.declared(shortDescription.orEmpty()), query)
}
