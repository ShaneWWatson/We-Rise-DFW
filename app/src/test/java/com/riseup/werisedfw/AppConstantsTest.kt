package com.riseup.werisedfw

import com.riseup.werisedfw.data.SeedData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppConstantsTest {

    @Test
    fun isNonNavigableAddress_handlesPlaceholdersBlankAndStreetAddresses() {
        assertTrue(AppConstants.isNonNavigableAddress(""))
        assertTrue(AppConstants.isNonNavigableAddress("   "))
        assertTrue(AppConstants.isNonNavigableAddress("Confidential — call first"))
        assertTrue(AppConstants.isNonNavigableAddress("confidential location"))
        assertTrue(AppConstants.isNonNavigableAddress("Address not listed — call first"))
        assertTrue(AppConstants.isNonNavigableAddress("  ADDRESS NOT LISTED  "))

        assertFalse(AppConstants.isNonNavigableAddress("123 Main St, Dallas, TX 75201"))
        // Non-navigability must be checked against the raw English address before translation.
        assertFalse(AppConstants.isNonNavigableAddress("Confidencial — llame primero"))
    }

    @Test
    fun allConfidentialSeedEntries_areMarkedNonNavigable() {
        val confidentialEntries = SeedData.all().filter {
            it.address.contains("confidential", ignoreCase = true)
        }
        assertTrue("Expected at least one confidential seed entry", confidentialEntries.isNotEmpty())
        for (entry in confidentialEntries) {
            assertTrue(
                "${entry.id} with address '${entry.address}' should be non-navigable",
                AppConstants.isNonNavigableAddress(entry.address),
            )
        }
    }

    @Test
    fun isConfidentialAddress_distinguishesConfidentialFromOtherPlaceholders() {
        assertTrue(AppConstants.isConfidentialAddress("Confidential — call first"))
        assertTrue(AppConstants.isConfidentialAddress("  confidential location"))
        assertFalse(AppConstants.isConfidentialAddress("Address not listed — call first"))
        assertFalse(AppConstants.isConfidentialAddress(""))
        assertFalse(AppConstants.isConfidentialAddress("123 Main St, Dallas, TX 75201"))
        assertFalse(AppConstants.isConfidentialAddress("Confidencial — llame primero"))
    }
}
