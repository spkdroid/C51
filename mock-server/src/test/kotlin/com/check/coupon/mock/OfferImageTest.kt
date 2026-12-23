package com.check.coupon.mock

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.io.path.deleteRecursively
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OfferImageTest {

    private val catalog = OfferCatalog.load()

    @Test
    fun `every offer has a known category`() {
        val known = setOf("pantry", "snacks", "health", "household", "personal_care")
        catalog.batch.offers.forEach { offer ->
            assertTrue(offer.category in known, "Offer ${offer.offerId} has category '${offer.category}'")
        }
    }

    @Test
    fun `every offer has an image, even with no photos available`() = testApplication {
        application { mockServerModule(imageRenderer = OfferImageRenderer(PackshotSource.None)) }

        catalog.batch.offers.forEach { offer ->
            val response = client.get("/images/${offer.offerId}.png?v=$IMAGE_VERSION")
            assertEquals(HttpStatusCode.OK, response.status, "image for ${offer.offerId}")
            assertEquals(ContentType.Image.PNG, response.contentType())
            val image = assertNotNull(ImageIO.read(ByteArrayInputStream(response.bodyAsBytes())))
            assertEquals(OfferImageRenderer.WIDTH, image.width)
            assertEquals(OfferImageRenderer.HEIGHT, image.height)
        }
    }

    @Test
    fun `a product photo is drawn in the middle of the image`() {
        val red = BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB).apply {
            createGraphics().apply { color = Color.RED; fillRect(0, 0, 120, 120); dispose() }
        }
        val renderer = OfferImageRenderer { red }
        val offer = catalog.find("40408")!!

        val image = decode(renderer.render(offer))

        val centre = Color(image.getRGB(image.width / 2, image.height / 2))
        assertTrue(centre.red > 200 && centre.green < 60 && centre.blue < 60, "centre pixel was $centre")
        assertEquals(true, renderer.usedPhoto[offer.offerId])
    }

    @Test
    fun `without a photo the offer gets an illustration on the plate`() {
        val renderer = OfferImageRenderer(PackshotSource.None)
        val offer = catalog.find("39271")!! // household

        val image = decode(renderer.render(offer))

        assertEquals(false, renderer.usedPhoto[offer.offerId])
        // The drawing uses the category's accent colour somewhere on the plate.
        val accent = Palette.of("household").accent
        val found = (150 until 450 step 4).any { y ->
            (250 until 550 step 4).any { x -> Color(image.getRGB(x, y)).isCloseTo(accent) }
        }
        assertTrue(found, "no household-blue pixels on the plate")
    }

    @Test
    fun `cached photos are used without going to the network`() {
        val dir = Files.createTempDirectory("packshots")
        try {
            val photo = BufferedImage(120, 120, BufferedImage.TYPE_INT_RGB)
            ImageIO.write(photo, "jpg", dir.resolve("40408.img").toFile())
            // Port 1 on loopback refuses connections, so any download attempt would fail.
            val offer = catalog.find("40408")!!.copy(imageUrl = "http://127.0.0.1:1/40408.jpg")

            val loaded = CachedRemotePackshots(dir).load(offer)

            assertNotNull(loaded)
            assertEquals(120, loaded.width)
        } finally {
            @OptIn(kotlin.io.path.ExperimentalPathApi::class)
            dir.deleteRecursively()
        }
    }

    @Test
    fun `an unreachable photo gives null so the renderer draws one`() {
        val dir = Files.createTempDirectory("packshots")
        try {
            val offer = catalog.find("40408")!!.copy(imageUrl = "http://127.0.0.1:1/40408.jpg")

            assertNull(CachedRemotePackshots(dir).load(offer))
            assertFalse(Files.list(dir).use { it.findAny().isPresent }, "nothing should be cached")
        } finally {
            @OptIn(kotlin.io.path.ExperimentalPathApi::class)
            dir.deleteRecursively()
        }
    }

    private fun decode(bytes: ByteArray): BufferedImage = assertNotNull(ImageIO.read(ByteArrayInputStream(bytes)))

    private fun Color.isCloseTo(other: Color) =
        kotlin.math.abs(red - other.red) < 12 && kotlin.math.abs(green - other.green) < 12 && kotlin.math.abs(blue - other.blue) < 12
}
