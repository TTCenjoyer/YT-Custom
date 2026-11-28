package pl.ttc.spokojny

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MusicSearchRankingTest {
    private fun hit(id: String, title: String) = PlaylistHit(id, title, "", "", 0)

    @Test fun hamiltonPlaylistBeatsUnrelatedResults() {
        val hits = listOf(
            hit("1", "Broadway hits"),
            hit("2", "The Hamilton Mixtape"),
            hit("3", "Hamilton (Original Broadway Cast Recording)"),
        )
        assertEquals("3", bestMusicPlaylist("hamilton", hits)?.id)
    }

    @Test fun exactTitleBeatsPrefixAndKeepsSourceOrderForTies() {
        val hits = listOf(hit("1", "Hamilton Soundtrack"), hit("2", "Hamilton"), hit("3", "HAMILTON"))
        assertEquals("2", bestMusicPlaylist("Hamilton", hits)?.id)
    }

    @Test fun unrelatedOrPartialWordTitlesDoNotBecomeTopPlaylist() {
        assertNull(bestMusicPlaylist("Hamilton", listOf(hit("1", "Hamiltonian music"), hit("2", "Broadway"))))
    }
}
