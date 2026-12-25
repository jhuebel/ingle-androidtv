package io.github.jhuebel.homeshelf.data

import org.junit.Assert.*
import org.junit.Test

class UrlsTest {
    @Test fun normalizeAddsSchemeAndTrimsSlashes() {
        assertEquals("http://192.168.1.5:13378", Urls.normalize(" 192.168.1.5:13378/ ", "http"))
        assertEquals("https://abs.example.com", Urls.normalize("abs.example.com//", "https"))
        assertEquals("http://x.local", Urls.normalize("HTTP://x.local", "https"))
        assertEquals("", Urls.normalize("   ", "http"))
        assertEquals("", Urls.normalize("http://", "http"))
    }

    @Test fun versionComparison() {
        assertTrue(Urls.versionAtLeast("2.38.0", "2.26.0"))
        assertTrue(Urls.versionAtLeast("2.26.0", "2.26.0"))
        assertTrue(Urls.versionAtLeast("3.0", "2.26.0"))
        assertFalse(Urls.versionAtLeast("2.25.9", "2.26.0"))
        assertFalse(Urls.versionAtLeast("1.9.9", "2.26.0"))
    }
}
