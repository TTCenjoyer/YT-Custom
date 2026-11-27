package pl.ttc.spokojny

import org.junit.Assert.*
import org.junit.Test

class ReleaseVersionTest {
    @Test fun semanticOrderingHandlesMultiDigitVersions() {
        assertTrue(ReleaseVersion.parse("v0.10.0")!! > ReleaseVersion.parse("0.9.9")!!)
        assertTrue(ReleaseVersion.parse("1.0.0")!! > ReleaseVersion.parse("0.99.99")!!)
        assertEquals(ReleaseVersion.parse("v0.1.1"), ReleaseVersion.parse("0.1.1"))
    }
    @Test fun malformedAndUnpublishedVersionFormatsAreRejected() {
        listOf("", "../file", "v0.1", "0.1.2-beta", "0.1.2/evil").forEach {
            assertNull(ReleaseVersion.parse(it))
        }
    }
    @Test fun updateDownloadsAreScopedToTheRepository() {
        assertTrue(trustedUpdateUrl("https://github.com/TTCenjoyer/YT-Custom/releases/download/v0.1.1/Spokojny-Video-0.1.1.apk"))
        assertFalse(trustedUpdateUrl("https://github.com/other/repo/releases/download/v0.1.1/app.apk"))
        assertFalse(trustedUpdateUrl("https://github.com.evil.example/TTCenjoyer/YT-Custom/releases/download/v0.1.1/app.apk"))
        assertFalse(trustedUpdateUrl("http://github.com/TTCenjoyer/YT-Custom/releases/download/v0.1.1/app.apk"))
    }
}
