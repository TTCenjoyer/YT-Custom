package pl.ttc.spokojny

import org.junit.Assert.assertEquals
import org.junit.Test

class TakeoutImportTest {
    private fun event(id: String, channel: String, time: Long) =
        WatchEntry(Clip(id, "Film $id", channel, "", ""), time)

    @Test fun importKeepsLocalEntriesAndNewestDuplicate() {
        val result = mergeTakeoutHistory(listOf(event("a", "A", 20)),
            listOf(event("a", "A", 10), event("b", "B", 30)))
        assertEquals(listOf("b", "a"), result.map { it.clip.id })
        assertEquals(20, result.last().time)
    }

    @Test fun frequentChannelsPrecedeExistingTopicsWithoutLosingThem() {
        val imported = listOf(event("a", "Nauka", 3), event("b", "Nauka", 2), event("c", "Jednorazowe", 1))
        assertEquals(listOf("Nauka", "muzyka"), mergeTakeoutTopics(listOf("muzyka"), imported))
    }
}
