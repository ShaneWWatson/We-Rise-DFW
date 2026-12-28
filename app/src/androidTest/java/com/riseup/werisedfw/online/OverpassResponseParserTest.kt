package com.riseup.werisedfw.online

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.riseup.werisedfw.data.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

/** Tests Overpass JSON parsing against Android's built-in `org.json` implementation. */
@RunWith(AndroidJUnit4::class)
class OverpassResponseParserTest {

    @Test
    fun parseOverpassResponse_parsesNodeAndWayCenterAndSkipsInvalid() {
        val json = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 1001,
                  "lat": 32.78,
                  "lon": -96.80,
                  "tags": {
                    "social_facility": "soup_kitchen",
                    "name": "City Kitchen"
                  }
                },
                {
                  "type": "way",
                  "id": 2002,
                  "center": { "lat": 32.75, "lon": -97.33 },
                  "tags": {
                    "social_facility": "clothing_bank",
                    "name": "Clothes Closet"
                  }
                },
                {
                  "type": "way",
                  "id": 3003,
                  "tags": {
                    "social_facility": "shelter"
                  }
                },
                {
                  "type": "node",
                  "id": 4004,
                  "lat": 32.78,
                  "lon": -96.80
                }
              ]
            }
        """.trimIndent()

        val parsed = OverpassRefresher.parseOverpassResponse(json)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.size)
        assertEquals("osm_1001", parsed[0].id)
        assertEquals(Category.FOOD, parsed[0].category)
        assertEquals("osm_way_2002", parsed[1].id)
        assertEquals(Category.CLOTHING, parsed[1].category)
    }

    @Test
    fun parseOverpassResponse_returnsNullForInvalidJson() {
        assertNull(OverpassRefresher.parseOverpassResponse("{ not json"))
        assertNull(OverpassRefresher.parseOverpassResponse("{}"))
    }
}
