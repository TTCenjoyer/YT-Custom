package pl.ttc.spokojny

import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem

class YoutubeSmokeTest {
    @Test fun publicSearchAndStreams() {
        if (System.getenv("YT_LIVE_TEST") != "1") return
        val downloader = OkDownloader()
        NewPipe.init(downloader, Localization("pl", "PL"))
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery("nauka kosmos", listOf("videos"), "")
        val results = SearchInfo.getInfo(service, handler).relatedItems.filterIsInstance<StreamInfoItem>()
        assertTrue("Search has results", results.isNotEmpty())
        val info = StreamInfo.getInfo(service, "https://www.youtube.com/watch?v=2dxAnZVCKbI")
        println("Search results=" + results.size + " audio=" + info.audioStreams.size + " video=" +
            (info.videoStreams.size + info.videoOnlyStreams.size))
        assertTrue("At least one playable stream", info.audioStreams.isNotEmpty() || info.videoStreams.isNotEmpty())
        val audio = info.audioStreams.first { it.isUrl }
        downloader.client.newCall(okhttp3.Request.Builder().url(audio.content)
            .header("User-Agent", OkDownloader.USER_AGENT).header("Range", "bytes=0-1023").build()).execute().use {
            assertTrue("Media bytes available, HTTP " + it.code, it.isSuccessful)
            assertTrue(it.body!!.byteStream().read() >= 0)
        }
    }

    @Test fun publicPlaylistSearchAndItems() {
        if (System.getenv("YT_LIVE_TEST") != "1") return
        NewPipe.init(OkDownloader(), Localization("pl", "PL"))
        val service = ServiceList.YouTube
        val filter = if (BuildConfig.MUSIC) "music_playlists" else "playlists"
        val handler = service.searchQHFactory.fromQuery("lofi", listOf(filter), "")
        val hits = SearchInfo.getInfo(service, handler).relatedItems.filterIsInstance<PlaylistInfoItem>()
        assertTrue("Playlist search has results", hits.isNotEmpty())
        val id = playlistId(hits.first().url)
        assertNotNull("Playlist URL has a supported ID", id)
        val playlist = PlaylistInfo.getInfo(service, "https://www.youtube.com/playlist?list=$id")
        assertTrue("Playlist has playable entries", playlist.relatedItems.isNotEmpty())
    }

    @Test fun hamiltonMusicPlaylistAppearsInSearch() {
        if (System.getenv("YT_LIVE_TEST") != "1" || !BuildConfig.MUSIC) return
        NewPipe.init(OkDownloader(), Localization("pl", "PL"))
        val service = ServiceList.YouTube
        val handler = service.searchQHFactory.fromQuery("Hamilton", listOf("music_playlists"), "")
        val hits = SearchInfo.getInfo(service, handler).relatedItems.filterIsInstance<PlaylistInfoItem>()
        println("Hamilton playlist titles=" + hits.take(10).map { it.name })
        assertTrue("A Hamilton playlist is available", hits.any {
            it.name.startsWith("Hamilton", ignoreCase = true)
        })
    }
}
