package pl.ttc.spokojny

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistLinkTest {
    @Test fun acceptsPlaylistAndWatchLinks() {
        assertEquals("PL123abc_-", playlistId("https://www.youtube.com/playlist?list=PL123abc_-"))
        assertEquals("PL123abc_-", playlistId("https://music.youtube.com/watch?v=abcdefghijk&list=PL123abc_-"))
    }

    @Test fun rejectsOtherHostsAndUnsafeIds() {
        assertNull(playlistId("https://example.com/playlist?list=PL123abc_-"))
        assertNull(playlistId("https://www.youtube.com/playlist?list=bad%2Fid"))
    }
}
