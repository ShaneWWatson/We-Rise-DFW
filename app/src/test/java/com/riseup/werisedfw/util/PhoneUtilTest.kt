package com.riseup.werisedfw.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneUtilTest {

    @Test
    fun extractDialableNumber_normalizesStandardAndInternationalNumbers() {
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("(214) 555-0100"))
        assertEquals("+12145550100", PhoneUtil.extractDialableNumber("+1 (214) 555-0100"))
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("214+555+0100"))
    }

    @Test
    fun extractDialableNumber_takesFirstNumberAndStripsExtensions() {
        assertEquals("+12145550100", PhoneUtil.extractDialableNumber("+1 214 555 0100; +1 214 555 0101"))
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("214-555-0100, 817-555-0199"))
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("214-555-0100 / 817-555-0199"))
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("(214) 555-0100 ext. 123"))
        assertEquals("2145550100", PhoneUtil.extractDialableNumber("214-555-0100 x42"))
    }

    @Test
    fun extractDialableNumber_returnsNullWhenNoDigits() {
        assertNull(PhoneUtil.extractDialableNumber(null))
        assertNull(PhoneUtil.extractDialableNumber(""))
        assertNull(PhoneUtil.extractDialableNumber("   "))
        assertNull(PhoneUtil.extractDialableNumber("call ahead"))
        assertNull(PhoneUtil.extractDialableNumber("+++"))
    }
}
