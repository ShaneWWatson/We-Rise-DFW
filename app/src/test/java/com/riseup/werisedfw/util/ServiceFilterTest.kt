package com.riseup.werisedfw.util

import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.Service
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServiceFilterTest {

    private fun makeService(
        id: String,
        category: Category,
        lat: Double,
        lon: Double,
        faithBased: Boolean = false,
    ) = Service(
        id = id,
        name = id,
        category = category,
        address = "1 Main St, Dallas, TX 75201",
        phone = null,
        hours = "ALL 00:00-23:59",
        latitude = lat,
        longitude = lon,
        faithBased = faithBased,
        blurb = "Test blurb",
    )

    @Test
    fun filtersByRadiusAndFaithAndSortsByDistance() {
        val originLat = 32.7767
        val originLon = -96.7970
        val nearSecular = makeService("near_secular", Category.FOOD, 32.7800, -96.7970, faithBased = false)
        val closerFaith = makeService("closer_faith", Category.FOOD, 32.7775, -96.7970, faithBased = true)
        val farOut = makeService("far_out", Category.FOOD, 33.2000, -96.7970, faithBased = false)
        val shelter = makeService("near_shelter", Category.SHELTER, 32.7820, -96.7970, faithBased = false)

        val all = listOf(nearSecular, closerFaith, farOut, shelter)

        val withFaith = ServiceFilter.computeResults(all, originLat, originLon, radiusMiles = 5, includeFaith = true)
        assertEquals(listOf("closer_faith", "near_secular"), withFaith[Category.FOOD]?.map { it.service.id })
        assertEquals(listOf("near_shelter"), withFaith[Category.SHELTER]?.map { it.service.id })
        assertTrue(withFaith.containsKey(Category.CLOTHING))
        assertTrue(withFaith[Category.CLOTHING].orEmpty().isEmpty())

        val withoutFaith = ServiceFilter.computeResults(all, originLat, originLon, radiusMiles = 5, includeFaith = false)
        assertEquals(listOf("near_secular"), withoutFaith[Category.FOOD]?.map { it.service.id })
        assertEquals(listOf("near_shelter"), withoutFaith[Category.SHELTER]?.map { it.service.id })
        assertTrue(withoutFaith.containsKey(Category.CLOTHING))
    }

    @Test
    fun marksConfidentialSheltersBeforeTranslation() {
        val confidential = makeService("conf", Category.SHELTER, 32.78, -96.80).copy(
            address = "Confidential — call first",
        )
        val missing = makeService("missing", Category.SHELTER, 32.78, -96.80).copy(
            address = "Address not listed — call first",
        )
        val street = makeService("street", Category.SHELTER, 32.78, -96.80)

        val results = ServiceFilter.computeResults(
            services = listOf(confidential, missing, street),
            lat = 32.78,
            lon = -96.80,
            radiusMiles = 5,
            includeFaith = true,
        )[Category.SHELTER].orEmpty().associateBy { it.service.id }

        assertTrue(results.getValue("conf").isConfidential)
        assertTrue(!results.getValue("missing").isConfidential)
        assertTrue(!results.getValue("street").isConfidential)
    }
}
