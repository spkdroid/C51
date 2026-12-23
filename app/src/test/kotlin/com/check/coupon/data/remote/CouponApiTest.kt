package com.check.coupon.data.remote

import com.check.coupon.di.NetworkModule
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.create
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CouponApiTest {

    private val server = MockWebServer()
    private lateinit var api: CouponApi

    @Before
    fun setUp() {
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .client(OkHttpClient())
            .addConverterFactory(NetworkModule.provideJson().asConverterFactory("application/json".toMediaType()))
            .build()
            .create()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `parses the coupon fixture and calls the original path without query`() = runTest {
        server.enqueue(MockResponse(body = fixture("coupons.json")))

        val response = api.getCoupons(latitude = null, longitude = null, radiusKm = null)

        val url = server.takeRequest().url
        assertEquals("/c51/coupons.php", url.encodedPath)
        assertNull(url.encodedQuery, "a search without location must not send query parameters")
        assertEquals(0, response.batchId)
        assertEquals(23, response.offers.size)
        with(response.offers[2]) {
            assertEquals("38744", offerId)
            assertEquals("Dawn", name)
            assertEquals(0.5, cashBack)
            assertNull(category, "the original payload has no category")
            assertNull(nearestStore)
        }
    }

    @Test
    fun `location search sends lat, lng and radius and parses the nearest store`() = runTest {
        server.enqueue(MockResponse(body = fixture("coupons_toronto.json")))

        val response = api.getCoupons(latitude = 43.653, longitude = -79.383, radiusKm = 25.0)

        val url = server.takeRequest().url
        assertEquals("43.653", url.queryParameter("lat"))
        assertEquals("-79.383", url.queryParameter("lng"))
        assertEquals("25.0", url.queryParameter("radius_km"))
        assertEquals(
            StoreDto("queen-west", "Queen West Market", "Toronto", latitude = 43.6472, longitude = -79.4006, distanceKm = 1.55),
            response.offers.first().nearestStore,
        )
        assertEquals("snacks", response.offers.first().category)
        assertEquals(2, response.offers.size)
    }

    @Test
    fun `tolerates unknown fields and missing optional fields`() = runTest {
        server.enqueue(MockResponse(body = """{"offers":[{"offer_id":"1","name":"A","extra":true}]}"""))

        val response = api.getCoupons(null, null, null)

        assertNull(response.batchId)
        assertEquals(OfferDto(offerId = "1", name = "A", imageUrl = null, cashBack = 0.0), response.offers.single())
    }

    @Test
    fun `server error surfaces as HttpException`() = runTest {
        server.enqueue(MockResponse(code = 500))

        assertFailsWith<HttpException> { api.getCoupons(null, null, null) }
    }

    @Test
    fun `bad request for an invalid location surfaces as HttpException`() = runTest {
        server.enqueue(MockResponse(code = 400, body = """{"error":"lat must be a number between -90 and 90"}"""))

        val error = assertFailsWith<HttpException> { api.getCoupons(99.0, 0.0, 25.0) }
        assertEquals(400, error.code())
    }

    @Test
    fun `malformed body surfaces as SerializationException`() = runTest {
        server.enqueue(MockResponse(body = "<html>not json</html>"))

        assertFailsWith<SerializationException> { api.getCoupons(null, null, null) }
    }

    private fun fixture(name: String): String =
        checkNotNull(javaClass.classLoader?.getResource(name)) { "Missing fixture $name" }.readText()
}
