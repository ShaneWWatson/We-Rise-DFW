package com.riseup.werisedfw.online

import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.DfwBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OverpassRefresherTest {

    @Test
    fun buildOverpassQuery_usesFixedDfwBoundsAndNwrCenter() {
        val query = OverpassRefresher.buildOverpassQuery()
        val expectedBbox = "${DfwBounds.SOUTH},${DfwBounds.WEST},${DfwBounds.NORTH},${DfwBounds.EAST}"
        assertTrue(query.contains("nwr[\"social_facility\"=\"food_bank\"]($expectedBbox)"))
        assertTrue(query.contains("out center 250;"))
    }

    @Test
    fun elementToService_mapsNodesAndWaysAndSanitizesWebsite() {
        val node = OverpassElement(
            type = "node",
            id = 42L,
            lat = 32.78,
            lon = -96.80,
            tags = mapOf(
                "social_facility" to "food_bank",
                "name" to "Downtown Pantry",
                "website" to "javascript:alert(1)",
                "opening_hours" to "Mo-Fr 09:00-17:00",
            ),
        )
        val nodeService = OverpassRefresher.elementToService(node)
        assertNotNull(nodeService)
        assertEquals("osm_42", nodeService!!.id)
        assertEquals(Category.FOOD, nodeService.category)
        assertNull(nodeService.website)

        val way = OverpassElement(
            type = "way",
            id = 99L,
            lat = 32.75,
            lon = -97.33,
            tags = mapOf(
                "amenity" to "shelter",
                "shelter_type" to "emergency",
                "name" to "Fort Worth Shelter",
                "website" to "example.org",
            ),
        )
        val wayService = OverpassRefresher.elementToService(way)
        assertNotNull(wayService)
        assertEquals("osm_way_99", wayService!!.id)
        assertEquals(Category.SHELTER, wayService.category)
        assertEquals("https://example.org", wayService.website)
    }

    @Test
    fun elementToService_skipsOutOfBoundsAndNaN() {
        val outside = OverpassElement(
            type = "node",
            id = 1L,
            lat = 30.2672,
            lon = -97.7431,
            tags = mapOf("social_facility" to "food_bank"),
        )
        val nan = OverpassElement(
            type = "node",
            id = 2L,
            lat = Double.NaN,
            lon = -96.80,
            tags = mapOf("social_facility" to "food_bank"),
        )
        assertNull(OverpassRefresher.elementToService(outside))
        assertNull(OverpassRefresher.elementToService(nan))
    }

    @Test
    fun composeAddress_handlesFullMissingHouseNumberAndEmpty() {
        assertEquals(
            "123 Main St, Dallas, TX 75201",
            OverpassRefresher.composeAddress(
                mapOf(
                    "addr:housenumber" to "123",
                    "addr:street" to "Main St",
                    "addr:city" to "Dallas",
                    "addr:state" to "TX",
                    "addr:postcode" to "75201",
                ),
            ),
        )
        assertEquals(
            "Main St, Dallas, TX 75201",
            OverpassRefresher.composeAddress(
                mapOf(
                    "addr:street" to "Main St",
                    "addr:city" to "Dallas",
                    "addr:state" to "TX",
                    "addr:postcode" to "75201",
                ),
            ),
        )
        assertEquals("Address not listed — call first", OverpassRefresher.composeAddress(emptyMap()))
    }

    @Test
    fun normalizeOpeningHours_parsesCommonFormatsAndNeverDefaultsUnknownTo247() {
        assertEquals("ALL 00:00-23:59", OverpassRefresher.normalizeOpeningHours("24/7"))
        assertEquals(
            "MON 09:00-17:00; TUE 09:00-17:00; WED 09:00-17:00; THU 09:00-17:00; FRI 09:00-17:00",
            OverpassRefresher.normalizeOpeningHours("Mo-Fr 09:00-17:00"),
        )
        assertEquals(
            "TUE 10:00-14:00; THU 10:00-14:00",
            OverpassRefresher.normalizeOpeningHours("Tu,Th 10:00-14:00"),
        )
        assertEquals(
            "MON 08:00-18:00; TUE 08:00-18:00; WED 08:00-18:00; THU 08:00-18:00; FRI 08:00-18:00; SAT 08:00-18:00; SUN CLOSED",
            OverpassRefresher.normalizeOpeningHours("Mo-Sa 08:00-18:00; Su off"),
        )
        assertEquals("", OverpassRefresher.normalizeOpeningHours(""))
        assertEquals("", OverpassRefresher.normalizeOpeningHours("by appointment"))
        assertEquals("", OverpassRefresher.normalizeOpeningHours("PH off; 1st Sa 09:00-12:00"))
    }

    @Test
    fun looksFaithBased_detectsReligionAndKeywords() {
        assertTrue(OverpassRefresher.looksFaithBased(mapOf("religion" to "christian")))
        assertTrue(OverpassRefresher.looksFaithBased(mapOf("name" to "First Baptist Food Pantry")))
        assertTrue(OverpassRefresher.looksFaithBased(mapOf("operator" to "Catholic Charities")))
        assertFalse(OverpassRefresher.looksFaithBased(mapOf("name" to "North Texas Food Bank")))
    }

    @Test
    fun normalizeOpeningHours_laterSegmentOverridesEarlierDay() {
        assertEquals(
            "MON 09:00-17:00; TUE 09:00-17:00; WED 09:00-17:00; THU 09:00-17:00; FRI 09:00-17:00; SAT 09:00-17:00; SUN CLOSED",
            OverpassRefresher.normalizeOpeningHours("Mo-Su 09:00-17:00; Su off"),
        )
        assertEquals(
            "MON 09:00-17:00; TUE 09:00-17:00; WED 10:00-14:00; THU 09:00-17:00; FRI 09:00-17:00",
            OverpassRefresher.normalizeOpeningHours("Mo-Fr 09:00-17:00; We 10:00-14:00"),
        )
    }
}
