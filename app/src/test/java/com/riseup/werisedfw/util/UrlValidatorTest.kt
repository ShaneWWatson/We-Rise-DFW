package com.riseup.werisedfw.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlValidatorTest {

    @Test
    fun validUrls_areNormalized() {
        assertEquals("https://ntfb.org", UrlValidator.normalizeWebUrl("https://ntfb.org"))
        assertEquals("http://example.org/help", UrlValidator.normalizeWebUrl("http://example.org/help"))
        assertEquals("https://EXAMPLE.ORG/path", UrlValidator.normalizeWebUrl("HTTPS://EXAMPLE.ORG/path"))
        assertEquals("https://ntfb.org", UrlValidator.normalizeWebUrl("ntfb.org"))
        assertEquals("https://ntfb.org", UrlValidator.normalizeWebUrl("  https://ntfb.org  "))
    }

    @Test
    fun unsafeOrMalformedUrls_areRejected() {
        assertNull(UrlValidator.normalizeWebUrl(null))
        assertNull(UrlValidator.normalizeWebUrl(""))
        assertNull(UrlValidator.normalizeWebUrl("   "))
        assertNull(UrlValidator.normalizeWebUrl("javascript:alert(1)"))
        assertNull(UrlValidator.normalizeWebUrl("file:///etc/passwd"))
        assertNull(UrlValidator.normalizeWebUrl("intent://scan/#Intent;end"))
        assertNull(UrlValidator.normalizeWebUrl("data:text/html,<script>alert(1)</script>"))
        assertNull(UrlValidator.normalizeWebUrl("tel:5551234"))
        assertNull(UrlValidator.normalizeWebUrl("http:example.org"))
        assertNull(UrlValidator.normalizeWebUrl("https://example.org/has space"))
        assertNull(UrlValidator.normalizeWebUrl("localhost"))
    }

    @Test
    fun rejectsUserInfoAndMalformedDotHosts() {
        assertNull(UrlValidator.normalizeWebUrl("https://ntfb.org@evil.com"))
        assertNull(UrlValidator.normalizeWebUrl("http://user:pass@example.org"))
        assertNull(UrlValidator.normalizeWebUrl("https://.."))
        assertNull(UrlValidator.normalizeWebUrl("https://.com"))
        assertNull(UrlValidator.normalizeWebUrl("https://example."))
        assertNull(UrlValidator.normalizeWebUrl("https://a..b"))
    }
}
