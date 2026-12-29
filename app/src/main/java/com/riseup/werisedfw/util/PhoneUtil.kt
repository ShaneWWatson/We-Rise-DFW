package com.riseup.werisedfw.util

/** Pure-Kotlin sanitization for untrusted phone strings from OSM tags or seed data. */
object PhoneUtil {

    private val EXTENSION_REGEX = Regex("""(?i)\s*(?:ext\.?|x)\s*\d+.*$""")
    private val MULTI_NUMBER_DELIMITERS = charArrayOf(';', ',', '/')

    /**
     * Extracts the first dialable phone number from [raw], stripping extensions and
     * keeping a leading `+` only when present at the start of the primary number.
     */
    fun extractDialableNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val primary = raw.split(*MULTI_NUMBER_DELIMITERS)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return null
        val withoutExt = EXTENSION_REGEX.replace(primary, "").trim()
        val hasLeadingPlus = withoutExt.startsWith("+")
        val digits = withoutExt.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return if (hasLeadingPlus) "+$digits" else digits
    }
}
