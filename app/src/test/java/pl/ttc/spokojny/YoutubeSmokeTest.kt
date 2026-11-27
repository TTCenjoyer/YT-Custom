package pl.ttc.spokojny

import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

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
}
