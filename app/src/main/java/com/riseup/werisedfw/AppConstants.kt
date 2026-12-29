package com.riseup.werisedfw

/** Shared app-wide constants and address classification helpers. */
object AppConstants {

    /** Identifies the app politely to OpenStreetMap tile and Overpass servers without identifying users. */
    val USER_AGENT: String =
        "WeRiseDFW/${BuildConfig.VERSION_NAME} (+https://github.com/ShaneWWatson/We-Rise-DFW)"

    /** Private SharedPreferences file storing OSMDroid configuration, excluded from backups. */
    const val OSMDROID_PREFS_NAME = "osmdroid_prefs"

    /** Source tag for providers bundled in [com.riseup.werisedfw.data.SeedData]. */
    const val SOURCE_SEED = "seed"

    /** Source tag for providers imported from OpenStreetMap Overpass. */
    const val SOURCE_OVERPASS = "overpass"

    /**
     * Returns `true` when [address] indicates a confidential location (such as a
     * domestic-violence shelter that must not expose a map pin or directions).
     */
    fun isConfidentialAddress(address: String): Boolean =
        address.trim().startsWith("Confidential", ignoreCase = true)

    /**
     * Returns `true` when [address] is a placeholder rather than a navigable street address
     * (for example, confidential domestic-violence shelter addresses or missing OSM addresses).
     */
    fun isNonNavigableAddress(address: String): Boolean {
        val trimmed = address.trim()
        return trimmed.isEmpty() ||
            isConfidentialAddress(trimmed) ||
            trimmed.startsWith("Address not listed", ignoreCase = true)
    }
}
