package com.riseup.werisedfw.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DistanceUtilTest {

    @Test
    fun identicalPoints_returnZero() {
        val distance = DistanceUtil.milesBetween(32.7767, -96.7970, 32.7767, -96.7970)
        assertEquals(0.0, distance, 0.0001)
    }

    @Test
    fun distance_isSymmetric() {
        val ab = DistanceUtil.milesBetween(32.7767, -96.7970, 32.7555, -97.3308)
        val ba = DistanceUtil.milesBetween(32.7555, -97.3308, 32.7767, -96.7970)
        assertEquals(ab, ba, 0.0001)
    }

    @Test
    fun dallasToFortWorth_matchesKnownDistance() {
        val miles = DistanceUtil.milesBetween(32.7767, -96.7970, 32.7555, -97.3308)
        assertEquals(31.0, miles, 1.0)
    }

    @Test
    fun antipodalPoints_doNotProduceNaN() {
        val miles = DistanceUtil.milesBetween(0.0, 0.0, 0.0, 180.0)
        assertFalse(miles.isNaN())
        assertEquals(Math.PI * 3958.8, miles, 1.0)
    }
}
