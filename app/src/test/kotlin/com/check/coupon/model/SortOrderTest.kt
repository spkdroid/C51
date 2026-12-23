package com.check.coupon.model

import com.check.coupon.testing.dawn
import com.check.coupon.testing.dove
import com.check.coupon.testing.sampleOffers
import com.check.coupon.testing.tide
import com.check.coupon.testing.triscuit
import org.junit.Test
import kotlin.test.assertEquals

class SortOrderTest {

    @Test
    fun `featured keeps server order`() {
        assertEquals(sampleOffers, sampleOffers.sortedWith(SortOrder.FEATURED))
    }

    @Test
    fun `name sort ignores case`() {
        val offers = listOf(tide, dawn.copy(name = "apple"), triscuit)
        assertEquals(listOf("apple", "Buy 2: Select TRISCUIT Crackers", "Tide Liquid Detergent"), offers.sortedWith(SortOrder.NAME).map { it.name })
    }

    @Test
    fun `cash back sorts are stable`() {
        assertEquals(listOf(dawn, triscuit, tide, dove), sampleOffers.sortedWith(SortOrder.CASH_BACK_ASCENDING))
        assertEquals(listOf(dove, triscuit, tide, dawn), sampleOffers.sortedWith(SortOrder.CASH_BACK_DESCENDING))
    }

    @Test
    fun `nearest puts offers without a store last`() {
        val far = tide.copy(store = OfferStore("Far", "Toronto", 9.0))
        val near = dawn.copy(store = OfferStore("Near", "Toronto", 0.4))
        val offers = listOf(triscuit, far, near)

        assertEquals(listOf(near, far, triscuit), offers.sortedWith(SortOrder.NEAREST))
    }

    @Test
    fun `geo point rounds to roughly 100 m`() {
        assertEquals(GeoPoint(43.653, -79.383), GeoPoint(43.65321, -79.38317).rounded())
        assertEquals(GeoPoint(43.654, -79.384), GeoPoint(43.6536, -79.3836).rounded())
    }
}
