package com.riseup.werisedfw.util

import com.riseup.werisedfw.AppConstants
import com.riseup.werisedfw.data.Category
import com.riseup.werisedfw.data.Service

/** A provider paired with its pre-computed distance in miles from the search origin. */
data class ServiceWithDistance(
    val service: Service,
    val distanceMiles: Double,
    val isConfidential: Boolean = false,
)

/** Pure-Kotlin filtering, distance sorting, and category partitioning for provider lists. */
object ServiceFilter {

    /**
     * Filters [services] by faith preference and [radiusMiles] around (`lat`, `lon`),
     * sorts ascending by distance, and returns a map containing keys for all three
     * [Category] values.
     */
    fun computeResults(
        services: List<Service>,
        lat: Double,
        lon: Double,
        radiusMiles: Int,
        includeFaith: Boolean,
    ): Map<Category, List<ServiceWithDistance>> {
        val grouped = services.asSequence()
            .filter { includeFaith || !it.faithBased }
            .map { svc ->
                ServiceWithDistance(
                    service = svc,
                    distanceMiles = DistanceUtil.milesBetween(lat, lon, svc.latitude, svc.longitude),
                    isConfidential = AppConstants.isConfidentialAddress(svc.address),
                )
            }
            .filter { it.distanceMiles <= radiusMiles }
            .sortedBy { it.distanceMiles }
            .toList()
            .groupBy { it.service.category }

        return mapOf(
            Category.FOOD to grouped[Category.FOOD].orEmpty(),
            Category.CLOTHING to grouped[Category.CLOTHING].orEmpty(),
            Category.SHELTER to grouped[Category.SHELTER].orEmpty(),
        )
    }
}
