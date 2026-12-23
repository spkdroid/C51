package com.check.coupon.data.repository

import com.check.coupon.data.local.OfferDao
import com.check.coupon.data.local.OfferEntity
import com.check.coupon.data.remote.CouponApi
import com.check.coupon.data.remote.CouponResponse
import com.check.coupon.data.remote.OfferDto
import com.check.coupon.data.remote.StoreDto
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DefaultOfferRepositoryTest {

    private val dao = FakeOfferDao()

    @Test
    fun `refresh without a location asks for every offer`() = runTest {
        val api = FakeCouponApi { CouponResponse(0, listOf(OfferDto("1", "Apple"))) }

        DefaultOfferRepository(api, dao).refresh(near = null)

        assertEquals(listOf(Query(null, null, null)), api.queries)
    }

    @Test
    fun `refresh near a point sends it rounded, with the nearby radius`() = runTest {
        val api = FakeCouponApi { CouponResponse(0, emptyList()) }

        DefaultOfferRepository(api, dao).refresh(near = GeoPoint(43.653216, -79.383184))

        assertEquals(listOf(Query(43.653, -79.383, NEARBY_RADIUS_KM)), api.queries)
    }

    @Test
    fun `refresh stores offers in server order with their nearest store`() = runTest {
        val api = FakeCouponApi {
            CouponResponse(
                batchId = 0,
                offers = listOf(
                    OfferDto("2", "Zucchini", "http://img/2.png", 2.0, StoreDto("queen-west", "Queen West Market", "Toronto", 1.55)),
                    OfferDto("1", "Apple", "http://img/1.png", 1.0),
                ),
            )
        }
        val repository = DefaultOfferRepository(api, dao)

        repository.refresh(near = GeoPoint(43.65, -79.38))

        val offers = repository.observeOffers().first()
        assertEquals(listOf("2", "1"), offers.map { it.id })
        assertEquals(OfferStore("Queen West Market", "Toronto", 1.55), offers.first().store)
        assertNull(offers.last().store)
        assertEquals("Apple", repository.observeOffer("1").first()?.name)
        assertNull(repository.observeOffer("missing").first())
    }

    @Test
    fun `category and store coordinates survive the round trip through the cache`() = runTest {
        val store = StoreDto("queen-west", "Queen West Market", "Toronto", latitude = 43.6472, longitude = -79.4006, distanceKm = 1.55)
        val api = FakeCouponApi {
            CouponResponse(
                batchId = 0,
                offers = listOf(
                    OfferDto("1", "Crackers", category = "snacks", nearestStore = store),
                    OfferDto("2", "Mystery", category = "not-a-category"),
                    OfferDto("3", "Legacy"),
                ),
            )
        }
        val repository = DefaultOfferRepository(api, dao)

        repository.refresh(near = GeoPoint(43.65, -79.38))

        val offers = repository.observeOffers().first()
        assertEquals(listOf(OfferCategory.SNACKS, OfferCategory.OTHER, OfferCategory.OTHER), offers.map { it.category })
        assertEquals(OfferStore("Queen West Market", "Toronto", 1.55, latitude = 43.6472, longitude = -79.4006), offers.first().store)
    }

    @Test
    fun `refresh reports how many offers it stored`() = runTest {
        val api = FakeCouponApi { CouponResponse(0, listOf(OfferDto("1", "Apple"), OfferDto("2", "Pear"))) }

        assertEquals(2, DefaultOfferRepository(api, dao).refresh())
    }

    @Test
    fun `refresh replaces the previous batch`() = runTest {
        dao.replaceAll(listOf(OfferEntity("old", "Old offer", null, 1.0, 0)))
        val repository = DefaultOfferRepository(FakeCouponApi { CouponResponse(0, listOf(OfferDto("new", "New offer"))) }, dao)

        repository.refresh()

        assertEquals(listOf("new"), repository.observeOffers().first().map { it.id })
    }

    @Test
    fun `failed refresh keeps the cache and rethrows`() = runTest {
        dao.replaceAll(listOf(OfferEntity("cached", "Cached offer", null, 1.0, 0)))
        val repository = DefaultOfferRepository(FakeCouponApi { throw IOException("offline") }, dao)

        assertFailsWith<IOException> { repository.refresh() }

        assertEquals(listOf("cached"), repository.observeOffers().first().map { it.id })
    }
}

private data class Query(val latitude: Double?, val longitude: Double?, val radiusKm: Double?)

private class FakeCouponApi(private val response: () -> CouponResponse) : CouponApi {
    val queries = mutableListOf<Query>()

    override suspend fun getCoupons(latitude: Double?, longitude: Double?, radiusKm: Double?): CouponResponse {
        queries += Query(latitude, longitude, radiusKm)
        return response()
    }
}

private class FakeOfferDao : OfferDao {
    private val rows = MutableStateFlow<List<OfferEntity>>(emptyList())

    override fun observeAll(): Flow<List<OfferEntity>> = rows.map { list -> list.sortedBy { it.position } }
    override fun observeById(offerId: String): Flow<OfferEntity?> = rows.map { list -> list.firstOrNull { it.offerId == offerId } }
    override suspend fun upsertAll(offers: List<OfferEntity>) {
        rows.value = (rows.value.associateBy { it.offerId } + offers.associateBy { it.offerId }).values.toList()
    }
    override suspend fun deleteAll() {
        rows.value = emptyList()
    }
    override suspend fun replaceAll(offers: List<OfferEntity>) {
        rows.value = offers
    }
}
