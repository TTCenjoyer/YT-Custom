package pl.ttc.spokojny

import org.junit.Assert.assertEquals
import org.junit.Test

class MusicHomePagesTest {
    @Test fun recommendsNineUniqueTracksWhenNothingIsPinned() {
        val songs = songs(12)
        val page = musicHomePages(emptyList(), (listOf(songs.first()) + songs).asSequence()).single()

        assertEquals(songs.take(9).map { MusicHomeTile.Track(it) }, page)
    }

    @Test fun keepsAllPinsAcrossPagesAndFillsOnlyTheLastPageWithTracks() {
        val pins = (1..11).map { "playlist-$it" }
        val songs = songs(20)
        val pages = musicHomePages(pins, songs.asSequence())

        assertEquals(2, pages.size)
        assertEquals(pins.take(9).map { MusicHomeTile.Playlist(it) }, pages[0])
        assertEquals(pins.drop(9).map { MusicHomeTile.Playlist(it) } +
            songs.take(7).map { MusicHomeTile.Track(it) }, pages[1])
    }

    @Test fun ninePinsFillOnePageWithoutCreatingAnExtraTrackPage() {
        val pins = (1..9).map { "playlist-$it" }

        assertEquals(listOf(pins.map { MusicHomeTile.Playlist(it) }),
            musicHomePages(pins, songs(12).asSequence()))
    }

    @Test fun emptySourcesStillHaveNineSlotsAndLinksToUsefulActions() {
        val page = musicHomePages(emptyList(), emptySequence()).single()

        assertEquals(9, page.size)
        assertEquals(MusicHomeTile.OpenPlaylists, page[0])
        assertEquals(MusicHomeTile.Search, page[1])
        assertEquals(List(7) { MusicHomeTile.Empty }, page.drop(2))
    }

    private fun songs(count: Int) = (1..count).map {
        Clip("song-$it", "Track $it", "Artist", "", "")
    }
}
