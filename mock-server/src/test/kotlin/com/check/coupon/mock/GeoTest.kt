package com.check.coupon.mock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeoTest {

    private val toronto = GeoPoint(43.6532, -79.3832)
    private val montreal = GeoPoint(45.5019, -73.5674)

    @Test
    fun `distance between Toronto and Montreal is about 504 km`() {
        val distance = distanceKm(toronto, montreal)
        assertTrue(distance in 500.0..510.0, "was $distance")
    }

    @Test
    fun `distance is symmetric and zero for the same point`() {
        assertEquals(distanceKm(toronto, montreal), distanceKm(montreal, toronto), 1e-9)
        assertEquals(0.0, distanceKm(toronto, toronto), 1e-9)
    }

    @Test
    fun `antipodal points are half the earth's circumference apart`() {
        val distance = distanceKm(GeoPoint(0.0, 0.0), GeoPoint(0.0, 180.0))
        assertTrue(distance in 20_000.0..20_040.0, "was $distance")
    }
}
