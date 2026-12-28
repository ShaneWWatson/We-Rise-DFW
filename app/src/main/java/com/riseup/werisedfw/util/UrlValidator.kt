package com.riseup.werisedfw.util

import java.net.URI
import java.net.URISyntaxException

/** Pure-Kotlin validation and normalization for untrusted external website URLs. */
object UrlValidator {

    private val SCHEME_PREFIX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")
    private val ALLOWED_SCHEMES = setOf("http", "https")

    /**
     * Validates and normalizes [raw] into an `http://` or `https://` URL string.
     *
     * Bare hostnames (such as `"ntfb.org"`) are prefixed with `"https://"`. Any
     * explicit non-web scheme (such as `javascript:`, `file:`, `intent:`, `data:`,
     * or `tel:`), malformed authority, whitespace, or control character returns `null`.
     */
    fun normalizeWebUrl(raw: String?): String? {
        val trimmed = raw?.trim() ?: return null
        if (trimmed.isEmpty()) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null

        val candidate = if (SCHEME_PREFIX.containsMatchIn(trimmed)) {
            val lower = trimmed.lowercase()
            when {
                lower.startsWith("https://") -> "https://" + trimmed.substring("https://".length)
                lower.startsWith("http://") -> "http://" + trimmed.substring("http://".length)
                else -> return null
            }
        } else {
            "https://$trimmed"
        }

        val uri = try {
            URI(candidate)
        } catch (_: URISyntaxException) {
            return null
        }

        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in ALLOWED_SCHEMES) return null
        val host = uri.host ?: return null
        if (host.isBlank() || !host.contains('.')) return null

        return uri.toASCIIString()
    }
}
