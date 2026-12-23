package com.check.coupon.mock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoreDirectoryTest {

    private val catalog = OfferCatalog.load()
    private val stores = StoreDirectory.load()

    @Test
    fun `every store only stocks offers that exist`() {
        val known = catalog.batch.offers.map { it.offerId }.toSet()
        stores.stores.forEach { store ->
            assertTrue(known.containsAll(store.offerIds), "${store.id} stocks unknown offers ${store.offerIds - known}")
        }
    }

    @Test
    fun `every offer is stocked by at least one store`() {
        val stocked = stores.stores.flatMap { it.offerIds }.toSet()
        assertEquals(catalog.batch.offers.map { it.offerId }.toSet(), stocked)
    }

    @Test
    fun `store ids are unique`() {
        assertEquals(stores.stores.size, stores.stores.map { it.id }.toSet().size)
    }
}
