package com.check.coupon.mock

import org.slf4j.LoggerFactory
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.time.Duration
import javax.imageio.ImageIO

/** Where product photos ("packshots") come from. Returns null when there's no photo for an offer. */
fun interface PackshotSource {
    fun load(offer: OfferJson): BufferedImage?

    companion object {
        /** No photos: every offer gets a drawn illustration. Used by tests and `--offline-images`. */
        val None = PackshotSource { null }
    }
}

/**
 * The original backend's product photos, still served by its CDN as 120x120 JPEGs. Each one is
 * downloaded once and kept in [cacheDir], so after the first run the server works offline. Nothing
 * is bundled in the repo, and any photo that can't be fetched falls back to an illustration.
 */
class CachedRemotePackshots(
    private val cacheDir: Path,
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build(),
) : PackshotSource {

    private val log = LoggerFactory.getLogger(CachedRemotePackshots::class.java)

    override fun load(offer: OfferJson): BufferedImage? {
        val cached = cacheDir.resolve("${offer.offerId}.img")
        if (Files.exists(cached)) {
            decode(Files.readAllBytes(cached))?.let { return it }
            Files.deleteIfExists(cached) // corrupt; fetch it again
        }
        val bytes = download(offer.imageUrl) ?: return null
        val image = decode(bytes) ?: return null.also { log.warn("Photo for offer {} isn't an image", offer.offerId) }
        runCatching {
            Files.createDirectories(cacheDir)
            val temp = Files.createTempFile(cacheDir, offer.offerId, ".part")
            Files.write(temp, bytes)
            Files.move(temp, cached, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure { log.warn("Couldn't cache the photo for offer {}: {}", offer.offerId, it.message) }
        return image
    }

    private fun download(url: String): ByteArray? = try {
        val request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).GET().build()
        val response = client.send(request, HttpResponse.BodyHandlers.ofByteArray())
        if (response.statusCode() == 200) {
            response.body()
        } else {
            log.info("No photo at {} (HTTP {}), drawing one instead", url, response.statusCode())
            null
        }
    } catch (e: Exception) {
        if (e is InterruptedException) Thread.currentThread().interrupt()
        log.info("Couldn't download {} ({}), drawing one instead", url, e.javaClass.simpleName)
        null
    }

    private fun decode(bytes: ByteArray): BufferedImage? = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()
}
