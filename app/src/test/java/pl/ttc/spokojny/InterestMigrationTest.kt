package pl.ttc.spokojny

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class InterestMigrationTest {
    @Test fun freshInstallHasNoTopicsAndNeedsSetup() {
        val prefs = preferencesFromJson(JSONObject())
        assertTrue(prefs.topics.isEmpty())
        assertFalse(prefs.interestSetupComplete)
        assertTrue(RecommendationEngine.queries(prefs).isEmpty())
    }

    @Test fun legacyPresetsAreRemovedButOtherPreferencesSurvive() {
        for (old in listOf(listOf("jazz", "lofi", "rock"), listOf("nauka", "historia", "technologia"))) {
            val prefs = preferencesFromJson(JSONObject().put("topics", JSONArray(old)).put("darkMode", false))
            assertTrue(prefs.topics.isEmpty())
            assertFalse(prefs.interestSetupComplete)
            assertFalse(prefs.darkMode)
        }
    }

    @Test fun existingCustomInterestsArePreservedWithoutRepeatingSetup() {
        val prefs = preferencesFromJson(JSONObject().put("topics", JSONArray(listOf("astronomia", "gitara"))))
        assertEquals(listOf("astronomia", "gitara"), prefs.topics)
        assertTrue(prefs.interestSetupComplete)
    }

    @Test fun skippingRemainsCompleteWithAnEmptyList() {
        val prefs = preferencesFromJson(JSONObject().put("topics", JSONArray()).put("interestSetupComplete", true))
        assertTrue(prefs.topics.isEmpty())
        assertTrue(prefs.interestSetupComplete)
    }

    @Test fun explicitUserSelectionCanMatchOldPreset() {
        val topics = listOf("jazz", "lofi", "rock")
        val prefs = preferencesFromJson(JSONObject().put("topics", JSONArray(topics)).put("interestSetupComplete", true))
        assertEquals(topics, prefs.topics)
        assertTrue(prefs.interestSetupComplete)
    }

    @Test fun oldSubscriptionImportIsRemovedOnlyFromMusic() {
        val stored = JSONObject().put("topics", JSONArray(listOf("Kanał A", "Kanał B")))
            .put("followed", JSONObject().put("a", "Kanał A").put("b", "Kanał B"))
            .put("interestSetupComplete", true)
        val prefs = preferencesFromJson(stored)
        if (BuildConfig.MUSIC) {
            assertTrue(prefs.topics.isEmpty())
            assertTrue(prefs.followed.isEmpty())
            assertFalse(prefs.interestSetupComplete)
        } else {
            assertEquals(2, prefs.topics.size)
            assertTrue(prefs.interestSetupComplete)
        }
    }
}
