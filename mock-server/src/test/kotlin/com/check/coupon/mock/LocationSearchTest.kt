package com.check.coupon.mock

import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LocationSearchTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `without a location the response is the original contract`() = testApplication {
        application { mockServerModule() }

        val body = client.get(COUPONS_PATH).bodyAsText()

        val root = json.parseToJsonElement(body).jsonObject
        assertFalse("location" in root, "location must only appear for location searches")
        val offers = json.decodeFromString<CouponBatch>(body).offers
        assertEquals(23, offers.size)
        assertTrue(offers.all { it.nearestStore == null })
        assertFalse("nearest_store" in body)
    }

    @Test
    fun `downtown Toronto gets the offers stocked by Toronto stores, nearest first`() = testApplication {
        application { mockServerModule() }

        val batch = search("lat=43.6532&lng=-79.3832")

        assertEquals(SearchArea(43.6532, -79.3832, DEFAULT_RADIUS_KM), batch.location)
        // queen-west (8 offers) + yorkville (7 offers), sharing 40433.
        assertEquals(14, batch.offers.size)
        val stores = batch.offers.map { assertNotNull(it.nearestStore) }
        assertTrue(stores.all { it.city == "Toronto" })
        assertEquals(stores.map { it.distanceKm }.sorted(), stores.map { it.distanceKm })
        assertEquals("queen-west", stores.first().id)
        assertEquals("40408", batch.offers.first().offerId, "ties keep catalogue order")
        assertEquals("queen-west", batch.offers.single { it.offerId == "40433" }.nearestStore?.id, "the closer of two stores wins")
    }

    @Test
    fun `emulator default location finds the Mountain View stores`() = testApplication {
        application { mockServerModule() }

        val batch = search("lat=37.4219983&lng=-122.084")

        assertEquals(9, batch.offers.size)
        assertEquals(setOf("shoreline", "castro-street"), batch.offers.map { it.nearestStore?.id }.toSet())
        assertEquals("shoreline", batch.offers.first().nearestStore?.id)
    }

    @Test
    fun `radius limits which stores count`() = testApplication {
        application { mockServerModule() }

        // The closest Toronto store is about 1.5 km from city hall.
        assertTrue(search("lat=43.6532&lng=-79.3832&radius_km=1").offers.isEmpty())
        assertEquals(8, search("lat=43.6532&lng=-79.3832&radius_km=2").offers.size)
    }

    @Test
    fun `a location with no stores nearby returns an empty batch`() = testApplication {
        application { mockServerModule() }

        val batch = search("lat=0&lng=0")

        assertTrue(batch.offers.isEmpty())
        assertEquals(SearchArea(0.0, 0.0, DEFAULT_RADIUS_KM), batch.location)
    }

    @Test
    fun `invalid location parameters are rejected`() = testApplication {
        application { mockServerModule() }

        listOf(
            "lat=43.6",
            "lng=-79.3",
            "lat=abc&lng=-79.3",
            "lat=91&lng=0",
            "lat=0&lng=181",
            "lat=0&lng=0&radius_km=0",
            "lat=0&lng=0&radius_km=501",
            "radius_km=10",
        ).forEach { query ->
            val response = client.get("$COUPONS_PATH?$query")
            assertEquals(HttpStatusCode.BadRequest, response.status, query)
            assertTrue(response.bodyAsText().contains("\"error\""), query)
        }
    }

    @Test
    fun `empty scenario still echoes the search area`() = testApplication {
        application { mockServerModule(scenarios = ScenarioState(Scenario.EMPTY)) }

        val batch = search("lat=43.6532&lng=-79.3832")

        assertTrue(batch.offers.isEmpty())
        assertNotNull(batch.location)
    }

    @Test
    fun `stores endpoint lists every store`() = testApplication {
        application { mockServerModule() }

        val stores = json.decodeFromString<StoreList>(client.get("/c51/stores").bodyAsText()).stores

        assertEquals(8, stores.size)
        assertEquals(setOf("Toronto", "Vancouver", "Montreal", "Mountain View"), stores.map { it.city }.toSet())
    }

    private suspend fun ApplicationTestBuilder.search(query: String): CouponBatch {
        val response: HttpResponse = client.get("$COUPONS_PATH?$query")
        assertEquals(HttpStatusCode.OK, response.status)
        return json.decodeFromString(response.bodyAsText())
    }
}
