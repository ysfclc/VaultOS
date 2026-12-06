package com.vaultos.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LinkCanonicalizerTest {
    @Test
    fun normalizesSchemeHostDefaultPortAndDotSegments() {
        assertEquals(
            "https://example.com/b?q=1#top",
            LinkCanonicalizer.canonicalize("HTTPS://Example.COM:443/a/../b?q=1#top")
        )
    }

    @Test
    fun preservesNonDefaultPortAndEncodedPath() {
        assertEquals(
            "http://example.com:8080/a%20b",
            LinkCanonicalizer.canonicalize("http://EXAMPLE.com:8080/a%20b")
        )
    }

    @Test
    fun rejectsNonWebSchemes() {
        assertThrows(IllegalArgumentException::class.java) {
            LinkCanonicalizer.canonicalize("javascript:alert(1)")
        }
    }

    @Test
    fun rejectsEmbeddedCredentials() {
        assertThrows(IllegalArgumentException::class.java) {
            LinkCanonicalizer.canonicalize("https://user:pass@example.com/private")
        }
    }

    @Test
    fun rejectsMissingHostAndInvalidPort() {
        assertThrows(IllegalArgumentException::class.java) {
            LinkCanonicalizer.canonicalize("https:/missing-host")
        }
        assertThrows(IllegalArgumentException::class.java) {
            LinkCanonicalizer.canonicalize("https://example.com:70000")
        }
    }
}
