package com.riseup.werisedfw.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class HoursParserTest {

    private fun calendarAt(dayOfWeek: Int, hour: Int, minute: Int): Calendar =
        Calendar.getInstance(TimeZone.getTimeZone("America/Chicago")).apply {
            set(Calendar.DAY_OF_WEEK, dayOfWeek)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun weekdayRange_handlesOpenClosedAndBoundaries() {
        val schedule = "MON 09:00-17:00; TUE 09:00-17:00"
        assertEquals(OpenStatus.OPEN, HoursParser.statusAt(schedule, calendarAt(Calendar.MONDAY, 9, 0)))
        assertEquals(OpenStatus.OPEN, HoursParser.statusAt(schedule, calendarAt(Calendar.MONDAY, 17, 0)))
        assertEquals(OpenStatus.CLOSED, HoursParser.statusAt(schedule, calendarAt(Calendar.MONDAY, 8, 59)))
        assertEquals(OpenStatus.CLOSED, HoursParser.statusAt(schedule, calendarAt(Calendar.MONDAY, 17, 1)))
        assertEquals(OpenStatus.CLOSED, HoursParser.statusAt(schedule, calendarAt(Calendar.WEDNESDAY, 12, 0)))
    }

    @Test
    fun allDaySchedule_isAlwaysOpen() {
        val schedule = "ALL 00:00-23:59"
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.SUNDAY, 0, 0)))
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.WEDNESDAY, 14, 30)))
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.SATURDAY, 23, 59)))
    }

    @Test
    fun austinStreetSplitOvernightSchedule_parsesProperly() {
        val schedule = "ALL 17:00-23:59,00:00-08:00"
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.TUESDAY, 22, 0)))
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.TUESDAY, 3, 30)))
        assertTrue(HoursParser.isOpenAt(schedule, calendarAt(Calendar.TUESDAY, 8, 0)))
        assertFalse(HoursParser.isOpenAt(schedule, calendarAt(Calendar.TUESDAY, 12, 0)))
    }

    @Test
    fun directOvernightRange_spansMidnight() {
        val schedule = "ALL 22:00-06:00"
        assertEquals(OpenStatus.OPEN, HoursParser.statusAt(schedule, calendarAt(Calendar.FRIDAY, 23, 0)))
        assertEquals(OpenStatus.OPEN, HoursParser.statusAt(schedule, calendarAt(Calendar.SATURDAY, 5, 59)))
        assertEquals(OpenStatus.CLOSED, HoursParser.statusAt(schedule, calendarAt(Calendar.SATURDAY, 12, 0)))
    }

    @Test
    fun explicitClosedToken_overridesAndNormalizesPrettyOutput() {
        val schedule = "MON 09:00-17:00; WED CLOSED"
        assertEquals(OpenStatus.CLOSED, HoursParser.statusAt(schedule, calendarAt(Calendar.WEDNESDAY, 10, 0)))
        val pretty = HoursParser.pretty(schedule, unknownLabel = "Unknown", closedLabel = "Closed")
        assertTrue(pretty.contains("Mon: 09:00-17:00"))
        assertTrue(pretty.contains("Wed: Closed"))
        assertFalse(pretty.contains("CLOSED"))
    }

    @Test
    fun blankOrMalformedSchedule_returnsUnknown() {
        assertEquals(OpenStatus.UNKNOWN, HoursParser.statusAt("", calendarAt(Calendar.MONDAY, 10, 0)))
        assertEquals(OpenStatus.UNKNOWN, HoursParser.statusAt("   ", calendarAt(Calendar.MONDAY, 10, 0)))
        assertEquals(OpenStatus.UNKNOWN, HoursParser.statusAt("call ahead", calendarAt(Calendar.MONDAY, 10, 0)))
        assertEquals(OpenStatus.UNKNOWN, HoursParser.statusAt("MON 25:99-30:00", calendarAt(Calendar.MONDAY, 10, 0)))
        assertEquals("Hours not listed — call ahead", HoursParser.pretty(""))
        assertEquals("Hours not listed — call ahead", HoursParser.pretty("not valid"))
    }
}
