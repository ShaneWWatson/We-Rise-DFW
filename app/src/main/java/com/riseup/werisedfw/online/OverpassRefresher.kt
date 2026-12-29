package com.riseup.werisedfw.online

import com.riseup.werisedfw.AppConstants
import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.DfwBounds
import com.riseup.werisedfw.data.Service
import com.riseup.werisedfw.util.UrlValidator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.coroutineContext

/** Reason why an Overpass API refresh did not succeed. */
enum class OverpassFailureReason {
    NETWORK_ERROR,
    RATE_LIMITED,
    SERVER_ERROR,
    INVALID_RESPONSE,
}

/** Result of querying the OpenStreetMap Overpass API. */
sealed interface OverpassResult {
    data class Success(val services: List<Service>) : OverpassResult
    data class Failure(val reason: OverpassFailureReason) : OverpassResult
}

/** Pure-Kotlin representation of an OSM element parsed from an Overpass JSON response. */
internal data class OverpassElement(
    val type: String,
    val id: Long,
    val lat: Double,
    val lon: Double,
    val tags: Map<String, String>,
)

/**
 * Online search for food, clothing, and shelter providers across the fixed
 * Dallas / Fort Worth bounding box using the OpenStreetMap Overpass API.
 *
 * Privacy:
 * - Queries the fixed [DfwBounds] rectangle rather than a box centered on the
 *   user's coordinates, so no user location leaves the device.
 * - Free, no API key, no account.
 * - Uses a polite versioned `User-Agent` and caps response size.
 */
object OverpassRefresher {

    private const val OVERPASS_ENDPOINT = "https://overpass-api.de/api/interpreter"
    private const val REQUEST_TIMEOUT_MS = 20_000
    private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

    private val OSM_DAY_ORDER = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    private val OSM_TO_APP_DAY = mapOf(
        "mo" to "MON",
        "tu" to "TUE",
        "we" to "WED",
        "th" to "THU",
        "fr" to "FRI",
        "sa" to "SAT",
        "su" to "SUN",
    )
    private val TIME_RANGE_REGEX = Regex("""^(\d{1,2}):(\d{2})-(\d{1,2}):(\d{2})$""")

    /**
     * Queries Overpass for service POIs inside the fixed [DfwBounds] area.
     */
    suspend fun searchDfw(): OverpassResult = withContext(Dispatchers.IO) {
        val query = buildOverpassQuery()
        val body = when (val response = postOverpass(query)) {
            is HttpOutcome.Body -> response.text
            is HttpOutcome.Error -> return@withContext OverpassResult.Failure(response.reason)
        }
        val parsed = parseOverpassResponse(body)
            ?: return@withContext OverpassResult.Failure(OverpassFailureReason.INVALID_RESPONSE)
        OverpassResult.Success(parsed)
    }

    // -----------------------------------------------------------------------
    // Query construction
    // -----------------------------------------------------------------------

    /**
     * Builds an Overpass QL query covering nodes, ways, and relations tagged
     * with relevant social-facility or shelter tags inside [DfwBounds].
     */
    internal fun buildOverpassQuery(): String {
        val bbox = "${DfwBounds.SOUTH},${DfwBounds.WEST},${DfwBounds.NORTH},${DfwBounds.EAST}"
        return """
            [out:json][timeout:15];
            (
              nwr["social_facility"="food_bank"]($bbox);
              nwr["social_facility"="soup_kitchen"]($bbox);
              nwr["social_facility"="clothing_bank"]($bbox);
              nwr["social_facility"="shelter"]($bbox);
              nwr["amenity"="social_facility"]["social_facility"~"food|cloth|shelter"]($bbox);
              nwr["amenity"="shelter"]["shelter_type"~"homeless|emergency"]($bbox);
            );
            out center 250;
        """.trimIndent()
    }

    // -----------------------------------------------------------------------
    // Networking
    // -----------------------------------------------------------------------

    private sealed interface HttpOutcome {
        data class Body(val text: String) : HttpOutcome
        data class Error(val reason: OverpassFailureReason) : HttpOutcome
    }

    /**
     * POSTs [query] to the Overpass endpoint with a hard byte cap and disconnects
     * immediately if the calling coroutine is cancelled.
     */
    private suspend fun postOverpass(query: String): HttpOutcome {
        val url = URI(OVERPASS_ENDPOINT).toURL()
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = REQUEST_TIMEOUT_MS
            readTimeout = REQUEST_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            setRequestProperty("User-Agent", AppConstants.USER_AGENT)
        }
        val completionHandle = coroutineContext.job.invokeOnCompletion { cause ->
            if (cause != null) {
                Dispatchers.IO.dispatch(EmptyCoroutineContext) { runCatching { conn.disconnect() } }
            }
        }
        return try {
            conn.outputStream.use { os ->
                val encoded = "data=" + URLEncoder.encode(query, StandardCharsets.UTF_8.name())
                os.write(encoded.toByteArray(StandardCharsets.UTF_8))
            }
            val code = conn.responseCode
            when {
                code == 429 -> HttpOutcome.Error(OverpassFailureReason.RATE_LIMITED)
                code in 500..599 -> HttpOutcome.Error(OverpassFailureReason.SERVER_ERROR)
                code !in 200..299 -> HttpOutcome.Error(OverpassFailureReason.NETWORK_ERROR)
                else -> readBoundedBody(conn)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            coroutineContext.ensureActive()
            HttpOutcome.Error(OverpassFailureReason.NETWORK_ERROR)
        } catch (_: SecurityException) {
            HttpOutcome.Error(OverpassFailureReason.NETWORK_ERROR)
        } finally {
            completionHandle.dispose()
            runCatching { conn.disconnect() }
        }
    }

    private fun readBoundedBody(conn: HttpURLConnection): HttpOutcome {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        conn.inputStream.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                if (out.size() + read > MAX_RESPONSE_BYTES) {
                    return HttpOutcome.Error(OverpassFailureReason.INVALID_RESPONSE)
                }
                out.write(buffer, 0, read)
            }
        }
        return HttpOutcome.Body(out.toString(StandardCharsets.UTF_8.name()))
    }

    // -----------------------------------------------------------------------
    // Response parsing
    // -----------------------------------------------------------------------

    /**
     * Converts an Overpass JSON response into a list of [Service] entries.
     * Returns `null` if [body] is not valid Overpass JSON.
     */
    internal fun parseOverpassResponse(body: String): List<Service>? {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val elements = root.optJSONArray("elements") ?: return null
        val out = ArrayList<Service>(elements.length())

        for (i in 0 until elements.length()) {
            val el = elements.optJSONObject(i) ?: continue
            val element = parseJsonElement(el) ?: continue
            val service = elementToService(element) ?: continue
            out += service
        }
        return out
    }

    private fun parseJsonElement(el: JSONObject): OverpassElement? {
        val type = el.optString("type").trim().lowercase(Locale.ROOT).ifEmpty { "node" }
        val id = el.optLong("id", -1L).takeIf { it >= 0L } ?: return null
        val (lat, lon) = if (type == "node") {
            el.optDouble("lat", Double.NaN) to el.optDouble("lon", Double.NaN)
        } else {
            val center = el.optJSONObject("center") ?: return null
            center.optDouble("lat", Double.NaN) to center.optDouble("lon", Double.NaN)
        }
        val tagsObj = el.optJSONObject("tags") ?: return null
        val tags = LinkedHashMap<String, String>()
        val keys = tagsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            if (!tagsObj.isNull(key)) {
                tags[key] = tagsObj.optString(key)
            }
        }
        return OverpassElement(
            type = type,
            id = id,
            lat = lat,
            lon = lon,
            tags = tags,
        )
    }

    /**
     * Converts a parsed [OverpassElement] into a [Service], or returns `null` if
     * it lacks valid coordinates within [DfwBounds] or a matching category.
     */
    internal fun elementToService(el: OverpassElement): Service? {
        if (el.id < 0L) return null
        if (!el.lat.isFinite() || !el.lon.isFinite()) return null
        if (!DfwBounds.contains(el.lat, el.lon)) return null

        val category = inferCategory(el.tags) ?: return null
        val name = el.tags["name"]?.trim().orEmpty().ifBlank { "Unnamed ${category.displayLabel()}" }
        val address = composeAddress(el.tags)
        val phone = el.tags["phone"]?.trim().orEmpty()
            .ifBlank { el.tags["contact:phone"]?.trim().orEmpty() }
            .ifBlank { null }
        val rawWebsite = el.tags["website"]?.trim().orEmpty()
            .ifBlank { el.tags["contact:website"]?.trim().orEmpty() }
            .ifBlank { null }
        val website = UrlValidator.normalizeWebUrl(rawWebsite)
        val hours = normalizeOpeningHours(el.tags["opening_hours"].orEmpty())
        val faithBased = looksFaithBased(el.tags)

        val normalizedType = el.type.trim().lowercase(Locale.ROOT)
        val serviceId = if (normalizedType == "node") {
            "osm_${el.id}"
        } else {
            "osm_${normalizedType}_${el.id}"
        }

        return Service(
            id = serviceId,
            name = name,
            category = category,
            address = address,
            phone = phone,
            hours = hours,
            latitude = el.lat,
            longitude = el.lon,
            faithBased = faithBased,
            blurb = buildBlurb(el.tags, category),
            website = website,
            source = AppConstants.SOURCE_OVERPASS,
        )
    }

    /** Map OSM tags to our [Category] enum. */
    internal fun inferCategory(tags: Map<String, String>): Category? {
        val social = tags["social_facility"]?.lowercase(Locale.ROOT).orEmpty()
        val amenity = tags["amenity"]?.lowercase(Locale.ROOT).orEmpty()
        val shelterType = tags["shelter_type"]?.lowercase(Locale.ROOT).orEmpty()
        return when {
            social.contains("food") || social == "soup_kitchen" -> Category.FOOD
            social.contains("cloth") -> Category.CLOTHING
            social == "shelter" || amenity == "shelter" || shelterType.isNotEmpty() -> Category.SHELTER
            else -> null
        }
    }

    /** Assembles a human-readable address string from OSM `addr:*` tags. */
    internal fun composeAddress(tags: Map<String, String>): String {
        val houseNumber = tags["addr:housenumber"]?.trim().orEmpty()
        val street = tags["addr:street"]?.trim().orEmpty()
        val city = tags["addr:city"]?.trim().orEmpty()
        val state = tags["addr:state"]?.trim().orEmpty()
        val postcode = tags["addr:postcode"]?.trim().orEmpty()

        val streetLine = listOf(houseNumber, street).filter { it.isNotBlank() }.joinToString(" ")
        val stateZip = listOf(state, postcode).filter { it.isNotBlank() }.joinToString(" ")
        val parts = listOf(streetLine, city, stateZip).filter { it.isNotBlank() }

        return if (parts.isEmpty()) "Address not listed — call first" else parts.joinToString(", ")
    }

    /**
     * Conservative conversion of OSM `opening_hours` into our compact format.
     *
     * Never defaults unrecognized values to 24/7; returns `""` instead so the UI
     * clearly displays hours as unknown rather than misleading users.
     */
    internal fun normalizeOpeningHours(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.equals("24/7", ignoreCase = true)) return "ALL 00:00-23:59"

        val segments = trimmed.split(";").map { it.trim() }.filter { it.isNotEmpty() }
        if (segments.isEmpty()) return ""

        val byDay = LinkedHashMap<String, String>()
        for (segment in segments) {
            val spaceIdx = segment.indexOf(' ')
            if (spaceIdx <= 0) return ""
            val dayPart = segment.substring(0, spaceIdx).trim()
            val timePart = segment.substring(spaceIdx + 1).trim()

            val days = parseOsmDays(dayPart) ?: return ""
            val formattedTimes = parseOsmTimes(timePart) ?: return ""
            for (day in days) {
                byDay[day] = formattedTimes
            }
        }
        return byDay.entries.joinToString("; ") { (day, times) -> "$day $times" }
    }

    private fun parseOsmDays(raw: String): List<String>? {
        val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        val result = mutableListOf<String>()
        for (part in parts) {
            val dash = part.indexOf('-')
            if (dash < 0) {
                val mapped = OSM_TO_APP_DAY[part.lowercase(Locale.ROOT)] ?: return null
                result += mapped
            } else {
                if (dash == 0 || dash != part.lastIndexOf('-')) return null
                val startKey = part.substring(0, dash).lowercase(Locale.ROOT)
                val endKey = part.substring(dash + 1).lowercase(Locale.ROOT)
                val startIdx = OSM_DAY_ORDER.indexOfFirst { it.equals(startKey, ignoreCase = true) }
                val endIdx = OSM_DAY_ORDER.indexOfFirst { it.equals(endKey, ignoreCase = true) }
                if (startIdx < 0 || endIdx < 0) return null

                var idx = startIdx
                while (true) {
                    val key = OSM_DAY_ORDER[idx].lowercase(Locale.ROOT)
                    result += OSM_TO_APP_DAY.getValue(key)
                    if (idx == endIdx) break
                    idx = (idx + 1) % OSM_DAY_ORDER.size
                }
            }
        }
        return result
    }

    private fun parseOsmTimes(raw: String): String? {
        if (raw.equals("off", ignoreCase = true) || raw.equals("closed", ignoreCase = true)) {
            return "CLOSED"
        }
        val parts = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null

        val normalized = mutableListOf<String>()
        for (part in parts) {
            val match = TIME_RANGE_REGEX.matchEntire(part) ?: return null
            val (sh, sm, eh, em) = match.destructured
            val startH = sh.toIntOrNull() ?: return null
            val startM = sm.toIntOrNull() ?: return null
            val endH = eh.toIntOrNull() ?: return null
            val endM = em.toIntOrNull() ?: return null
            if (!isValidClockTime(startH, startM) || !isValidClockTime(endH, endM)) return null
            normalized += String.format(Locale.US, "%02d:%02d-%02d:%02d", startH, startM, endH, endM)
        }
        return normalized.joinToString(",")
    }

    private fun isValidClockTime(hour: Int, minute: Int): Boolean =
        (hour == 24 && minute == 0) || (hour in 0..23 && minute in 0..59)

    /**
     * Heuristically determines whether a provider is faith-based by checking the
     * `religion` tag and looking for religious keywords in `operator` and `name`.
     */
    internal fun looksFaithBased(tags: Map<String, String>): Boolean {
        val religion = tags["religion"].orEmpty()
        val operator = tags["operator"]?.lowercase(Locale.ROOT).orEmpty()
        val name = tags["name"]?.lowercase(Locale.ROOT).orEmpty()
        if (religion.isNotBlank()) return true
        val religiousTokens = listOf(
            "church", "ministries", "ministry", "catholic", "baptist",
            "methodist", "lutheran", "christian", "salvation army", "jewish",
            "islamic", "mosque", "synagogue", "diocese", "parish",
        )
        return religiousTokens.any { it in operator || it in name }
    }

    /** Returns the OSM `description` tag, or a generic fallback blurb for the given [category]. */
    internal fun buildBlurb(tags: Map<String, String>, category: Category): String {
        val description = tags["description"]?.trim().orEmpty()
        if (description.isNotBlank()) return description
        return "Listed on OpenStreetMap as a ${category.displayLabel().lowercase(Locale.ROOT)} service. " +
            "Hours and details may be incomplete; call ahead to confirm."
    }
}

/** User-friendly label for a [Category]. Kept private to this file. */
private fun Category.displayLabel(): String = when (this) {
    Category.FOOD -> "Food"
    Category.CLOTHING -> "Clothing"
    Category.SHELTER -> "Shelter"
}
