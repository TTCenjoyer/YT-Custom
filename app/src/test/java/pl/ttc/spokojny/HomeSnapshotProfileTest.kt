package pl.ttc.spokojny

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSnapshotProfileTest {
    @Test fun profileKeepsExistingChoicesWithoutDuplicates() {
        val original = listOf("my own topic", HomeSnapshotProfile.topics.first())
        val merged = HomeSnapshotProfile.merge(original)
        assertEquals(1, merged.count { it == HomeSnapshotProfile.topics.first() })
        assertTrue("my own topic" in merged)
        assertEquals(HomeSnapshotProfile.topics.first(), merged.first())
    }

    @Test fun musicAndVideoProfilesStayDistinct() {
        if (BuildConfig.MUSIC) {
            assertTrue(HomeSnapshotProfile.topics.any { "Hamilton" in it })
            assertTrue(HomeSnapshotProfile.topics.none { "Surviving Mars" in it })
        } else {
            assertTrue(HomeSnapshotProfile.topics.any { "Surviving Mars" in it })
            assertTrue(HomeSnapshotProfile.topics.none { "Hazbin" in it })
        }
    }
}
