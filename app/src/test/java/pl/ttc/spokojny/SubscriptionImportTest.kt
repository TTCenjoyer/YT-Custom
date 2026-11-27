package pl.ttc.spokojny

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class SubscriptionImportTest {
    private fun channel(id: String, name: String = id) = AccountItem(id, name, "", "", "", null)

    @Test fun importReadsEveryPageAndDeduplicatesChannels() = runBlocking {
        val requested = mutableListOf<String>()
        val channels = subscriptionChoices { page ->
            requested += page
            if (page.isEmpty()) AccountPage(listOf(channel("a"), channel("b")), "page2")
            else AccountPage(listOf(channel("b"), channel("c"), channel("", "invalid")), "")
        }
        assertEquals(listOf("", "page2"), requested)
        assertEquals(listOf("a", "b", "c"), channels.map { it.id })
    }

    @Test fun repeatingPageFailsInsteadOfLoopingForever() = runBlocking {
        try {
            subscriptionChoices { AccountPage(listOf(channel("a")), "repeated") }
            fail("A repeating page must stop the import")
        } catch (expected: IOException) {
            assertTrue(expected.message.orEmpty().contains("powtarzającą"))
        }
    }

    @Test fun failedPageDoesNotReturnAPartialImport() = runBlocking {
        try {
            subscriptionChoices { page ->
                if (page.isEmpty()) AccountPage(listOf(channel("a")), "page2")
                else throw IOException("offline")
            }
            fail("Failed import must be retryable without a partial result")
        } catch (expected: IOException) {
            assertEquals("offline", expected.message)
        }
    }
}
