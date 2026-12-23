package com.check.coupon.mock

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MockServerTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `coupons endpoint serves the original contract`() = testApplication {
        application { mockServerModule() }

        val response = client.get(COUPONS_PATH)

        assertEquals(HttpStatusCode.OK, response.status)
        assertTrue(response.contentType()!!.match(ContentType.Application.Json))
        val batch = json.decodeFromString<CouponBatch>(response.bodyAsText())
        assertEquals(0, batch.batchId)
        assertEquals(23, batch.offers.size)
        val first = batch.offers.first()
        assertEquals("40408", first.offerId)
        assertEquals("Buy 2: Select TRISCUIT Crackers", first.name)
        assertEquals(1.0, first.cashBack)
    }

    @Test
    fun `image urls point back at the host the client used`() = testApplication {
        application { mockServerModule() }

        val response = client.get(COUPONS_PATH) { header(HttpHeaders.Host, "10.0.2.2:8080") }

        val batch = json.decodeFromString<CouponBatch>(response.bodyAsText())
        assertEquals("http://10.0.2.2:8080/images/40408.png?v=$IMAGE_VERSION", batch.offers.first().imageUrl)
    }

    @Test
    fun `offer images are generated as png`() = testApplication {
        application { mockServerModule() }

        val response = client.get("/images/40408.png")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.PNG, response.contentType())
        val image = assertNotNull(ImageIO.read(ByteArrayInputStream(response.bodyAsBytes())))
        assertEquals(OfferImageRenderer.WIDTH, image.width)
        assertEquals(OfferImageRenderer.HEIGHT, image.height)
    }

    @Test
    fun `unknown offer image is not found`() = testApplication {
        application { mockServerModule() }

        assertEquals(HttpStatusCode.NotFound, client.get("/images/nope.png").status)
    }

    @Test
    fun `scenarios can be switched at runtime`() = testApplication {
        application { mockServerModule() }

        assertEquals(HttpStatusCode.OK, client.post("/_mock/scenario/error").status)
        assertEquals(HttpStatusCode.InternalServerError, client.get(COUPONS_PATH).status)

        client.post("/_mock/scenario/empty")
        val empty = json.decodeFromString<CouponBatch>(client.get(COUPONS_PATH).bodyAsText())
        assertTrue(empty.offers.isEmpty())

        client.post("/_mock/scenario/normal")
        val normal = json.decodeFromString<CouponBatch>(client.get(COUPONS_PATH).bodyAsText())
        assertEquals(23, normal.offers.size)

        assertEquals(HttpStatusCode.BadRequest, client.post("/_mock/scenario/bogus").status)
    }

    @Test
    fun `command line arguments are parsed`() {
        val options = parseArgs(arrayOf("--port", "9090", "--scenario", "slow", "--host", "127.0.0.1"))
        assertEquals(Options(host = "127.0.0.1", port = 9090, scenario = Scenario.SLOW), options)
    }
}
