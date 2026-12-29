package com.riseup.werisedfw.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Open/closed status derived from a provider's encoded opening-hours schedule. */
enum class OpenStatus {
    OPEN,
    CLOSED,
    UNKNOWN,
}

/**
 * Parser and formatter for the app's compact opening-hours format.
 *
 * Format:
 *  - One token per day, separated by `;`.
 *  - Day prefix is one of `MON TUE WED THU FRI SAT SUN`, or `ALL` for every day.
 *  - Times are 24-hour `HH:MM-HH:MM`. Multiple ranges per day are comma-separated.
 *  - Days with no entry in a valid schedule are treated as closed.
 *  - Blank or unparseable schedules return [OpenStatus.UNKNOWN].
 *
 * Examples:
 * ```
 * "MON 09:00-17:00; TUE 09:00-17:00; WED CLOSED"
 * "MON 06:00-10:00,17:00-19:00"
 * "ALL 22:00-06:00"      // overnight span
 * "ALL 00:00-23:59"      // 24/7
 * ```
 */
object HoursParser {

    private val DAYS = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
    private val DAYS_SET = DAYS.toSet()
    private val DAYS_IN_DISPLAY_ORDER = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    private val DISPLAY_LABELS = mapOf(
        "MON" to "Mon",
        "TUE" to "Tue",
        "WED" to "Wed",
        "THU" to "Thu",
        "FRI" to "Fri",
        "SAT" to "Sat",
        "SUN" to "Sun",
    )
    private val DFW_TIME_ZONE: TimeZone = TimeZone.getTimeZone("America/Chicago")

    /** Returns a [Calendar] representing the current wall-clock time in Dallas / Fort Worth. */
    fun defaultCalendar(): Calendar = Calendar.getInstance(DFW_TIME_ZONE)

    /**
     * Returns whether the schedule says the provider is [OpenStatus.OPEN],
     * [OpenStatus.CLOSED], or [OpenStatus.UNKNOWN] at [calendar]'s wall-clock time.
     */
    fun statusAt(hoursString: String, calendar: Calendar = defaultCalendar()): OpenStatus {
        val byDay = resolveScheduleByDay(hoursString) ?: return OpenStatus.UNKNOWN

        val todayIdx = calendar[Calendar.DAY_OF_WEEK] - 1
        val todayKey = DAYS[todayIdx]
        val yesterdayKey = DAYS[(todayIdx + DAYS.size - 1) % DAYS.size]
        val nowMinutes = (calendar.get(Calendar.HOUR_OF_DAY) * 60) + calendar.get(Calendar.MINUTE)

        val todayRanges = byDay[todayKey]
        if (todayRanges != null && !todayRanges.equals("CLOSED", ignoreCase = true) &&
            anyRangeStartsOrMatchesToday(todayRanges, nowMinutes)
        ) {
            return OpenStatus.OPEN
        }

        val yesterdayRanges = byDay[yesterdayKey]
        if (yesterdayRanges != null && !yesterdayRanges.equals("CLOSED", ignoreCase = true) &&
            anyOvernightCarryoverMatches(yesterdayRanges, nowMinutes)
        ) {
            return OpenStatus.OPEN
        }

        return OpenStatus.CLOSED
    }

    /**
     * Returns `true` if the schedule says the provider is open at [calendar]'s wall-clock time.
     *
     * @param hoursString Encoded schedule in the app's hours format.
     * @param calendar The point in time to check against; defaults to now in DFW time.
     */
    fun isOpenAt(hoursString: String, calendar: Calendar = defaultCalendar()): Boolean =
        statusAt(hoursString, calendar) == OpenStatus.OPEN

    /**
     * Formats [hoursString] as a multi-line, human-readable schedule.
     *
     * Returns [unknownLabel] when [hoursString] is blank or contains no valid day entries.
     */
    fun pretty(
        hoursString: String,
        unknownLabel: String = "Hours not listed — call ahead",
        closedLabel: String = "Closed",
    ): String {
        val byDay = resolveScheduleByDay(hoursString) ?: return unknownLabel

        return DAYS_IN_DISPLAY_ORDER.joinToString("\n") { day ->
            val raw = byDay[day]
            val value = if (raw == null || raw.equals("CLOSED", ignoreCase = true)) {
                closedLabel
            } else {
                raw
            }
            "${DISPLAY_LABELS[day]}: $value"
        }
    }

    // -------------------------------------------------------------------
    // Internals
    // -------------------------------------------------------------------

    /**
     * Resolves valid tokens in [hoursString] into effective per-day schedules using
     * last-rule-wins precedence (so later day overrides replace earlier `ALL` or day rules).
     */
    private fun resolveScheduleByDay(hoursString: String): Map<String, String>? {
        if (hoursString.isBlank()) return null
        val byDay = LinkedHashMap<String, String>()
        for (token in tokenize(hoursString)) {
            val (key, ranges) = splitDayAndRanges(token) ?: continue
            if (key != "ALL" && key !in DAYS_SET) continue
            if (!isValidRanges(ranges)) continue
            if (key == "ALL") {
                DAYS.forEach { byDay[it] = ranges }
            } else {
                byDay[key] = ranges
            }
        }
        return byDay.takeIf { it.isNotEmpty() }
    }

    /** Splits [hoursString] on `;` and trims whitespace, discarding empty tokens. */
    private fun tokenize(hoursString: String): List<String> =
        hoursString.split(";").asSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()

    /**
     * Splits a single token (e.g. `"MON 09:00-17:00"`) into its day key and
     * time-range string. Returns `null` if the token is malformed.
     */
    private fun splitDayAndRanges(token: String): Pair<String, String>? {
        val parts = token.split(" ", limit = 2)
        if (parts.size < 2) return null
        return parts[0].uppercase(Locale.ROOT) to parts[1].trim()
    }

    private fun isValidRanges(ranges: String): Boolean {
        if (ranges.equals("CLOSED", ignoreCase = true)) return true
        val parts = ranges.split(",")
        return parts.isNotEmpty() && parts.all { parseRange(it) != null }
    }

    /**
     * Returns `true` if [nowMinutes] falls within any same-day range or the pre-midnight
     * portion of an overnight range (`end < start`) starting on the current day.
     */
    private fun anyRangeStartsOrMatchesToday(ranges: String, nowMinutes: Int): Boolean =
        ranges.split(",").any { range ->
            val (start, end) = parseRange(range) ?: return@any false
            if (end >= start) {
                nowMinutes in start..end
            } else {
                nowMinutes >= start
            }
        }

    /**
     * Returns `true` if [nowMinutes] falls within the post-midnight carryover portion
     * (`00:00..end`) of an overnight range (`end < start`) that started yesterday.
     */
    private fun anyOvernightCarryoverMatches(ranges: String, nowMinutes: Int): Boolean =
        ranges.split(",").any { range ->
            val (start, end) = parseRange(range) ?: return@any false
            end < start && nowMinutes <= end
        }

    private fun parseRange(raw: String): Pair<Int, Int>? {
        val r = raw.trim()
        val dash = r.indexOf('-')
        if (dash <= 0 || dash != r.lastIndexOf('-')) return null
        val start = parseHm(r.substring(0, dash)) ?: return null
        val end = parseHm(r.substring(dash + 1)) ?: return null
        return start to end
    }

    /** Parses `"HH:MM"` into minutes-since-midnight, validating clock bounds (plus `24:00`). */
    private fun parseHm(s: String): Int? {
        val t = s.trim()
        val colon = t.indexOf(':')
        if (colon <= 0 || colon != t.lastIndexOf(':')) return null
        val h = t.substring(0, colon).toIntOrNull() ?: return null
        val m = t.substring(colon + 1).toIntOrNull() ?: return null
        if (h == 24 && m == 0) return 1440
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }
}
