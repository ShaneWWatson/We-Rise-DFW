package com.riseup.werisedfw.data

import com.riseup.werisedfw.util.HoursParser
import com.riseup.werisedfw.util.OpenStatus
import com.riseup.werisedfw.util.UrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDataAndBoundsTest {

    @Test
    fun allSeedEntries_areValidAndWithinDfwBounds() {
        val entries = SeedData.all()
        assertTrue("SeedData should not be empty", entries.isNotEmpty())

        val ids = entries.map { it.id }
        assertEquals("SeedData IDs must be unique", ids.size, ids.toSet().size)

        for (entry in entries) {
            assertTrue("Blank id", entry.id.isNotBlank())
            assertTrue("Blank name for ${entry.id}", entry.name.isNotBlank())
            assertTrue("Blank address for ${entry.id}", entry.address.isNotBlank())
            assertTrue("Blank blurb for ${entry.id}", entry.blurb.isNotBlank())
            assertTrue(
                "${entry.id} coordinates (${entry.latitude}, ${entry.longitude}) outside DfwBounds",
                DfwBounds.contains(entry.latitude, entry.longitude),
            )
            assertTrue(
                "${entry.id} has unparseable hours: ${entry.hours}",
                HoursParser.statusAt(entry.hours) != OpenStatus.UNKNOWN,
            )
            entry.website?.let { website ->
                assertNotNull(
                    "${entry.id} has invalid website: $website",
                    UrlValidator.normalizeWebUrl(website),
                )
            }
        }
    }

    @Test
    fun dfwBounds_acceptsDfwCitiesAndRejectsOutsideOrNaN() {
        assertTrue(DfwBounds.contains(32.7767, -96.7970)) // Dallas
        assertTrue(DfwBounds.contains(32.7555, -97.3308)) // Fort Worth
        assertTrue(DfwBounds.contains(33.0198, -96.6989)) // Plano
        assertTrue(DfwBounds.contains(33.1972, -96.6398)) // McKinney

        assertFalse(DfwBounds.contains(30.2672, -97.7431)) // Austin
        assertFalse(DfwBounds.contains(29.7604, -95.3698)) // Houston
        assertFalse(DfwBounds.contains(Double.NaN, -96.8))
        assertFalse(DfwBounds.contains(32.8, Double.NaN))
    }
}
