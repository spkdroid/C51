package com.check.coupon.mock

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToLong

/**
 * Wire format of `GET /c51/coupons.php`. Without a location it is exactly the original production
 * payload; `location` and each offer's `nearest_store` only appear for location searches.
 */
@Serializable
data class CouponBatch(
    @SerialName("batch_id") val batchId: Int,
    @SerialName("location") val location: SearchArea? = null,
    @SerialName("offers") val offers: List<OfferJson>,
)

@Serializable
data class SearchArea(
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("radius_km") val radiusKm: Double,
) {
    val point: GeoPoint get() = GeoPoint(latitude, longitude)
}

@Serializable
data class OfferJson(
    @SerialName("offer_id") val offerId: String,
    @SerialName("name") val name: String,
    @SerialName("image_url") val imageUrl: String,
    @SerialName("cash_back") val cashBack: Double,
    /** One of pantry, snacks, health, household, personal_care. Older clients ignore it. */
    @SerialName("category") val category: String,
    @SerialName("nearest_store") val nearestStore: NearestStore? = null,
)

@Serializable
data class NearestStore(
    @SerialName("store_id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("city") val city: String,
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("distance_km") val distanceKm: Double,
)

/** The offers recovered from the original app's test fixture, bundled as `coupons.json`. */
class OfferCatalog(val batch: CouponBatch) {

    private val byId = batch.offers.associateBy { it.offerId }

    fun find(offerId: String): OfferJson? = byId[offerId]

    /**
     * The batch with every `image_url` pointing at this server's `/images` endpoint, which always has
     * an image (see [OfferImageRenderer]). The catalogue keeps the original CDN address as the photo
     * source. [baseUrl] is derived from the request's Host header, so the URLs work from the emulator
     * (10.0.2.2), adb reverse (localhost) or a LAN address alike. The version parameter changes when
     * the artwork does, so apps don't keep old images from their cache.
     */
    fun withLocalImages(baseUrl: String): CouponBatch =
        batch.copy(offers = batch.offers.map { it.copy(imageUrl = "$baseUrl/images/${it.offerId}.png?v=$IMAGE_VERSION") })

    /**
     * Offers stocked by a store inside [area], nearest first (ties keep the catalogue order), each
     * annotated with the closest store that carries it.
     */
    fun nearby(baseUrl: String, area: SearchArea, stores: StoreDirectory): CouponBatch {
        val nearest = stores.nearestStoreByOffer(area.point, area.radiusKm)
        val offers = withLocalImages(baseUrl).offers
            .withIndex()
            .mapNotNull { (index, offer) -> nearest[offer.offerId]?.let { (store, distance) -> Triple(index, offer, store to distance) } }
            .sortedWith(compareBy({ it.third.second }, { it.first }))
            .map { (_, offer, nearestStore) ->
                val (store, distance) = nearestStore
                offer.copy(
                    nearestStore = NearestStore(
                        id = store.id,
                        name = store.name,
                        city = store.city,
                        latitude = store.latitude,
                        longitude = store.longitude,
                        distanceKm = distance.roundTo(2),
                    ),
                )
            }
        return batch.copy(location = area, offers = offers)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(resource: String = "/coupons.json"): OfferCatalog {
            val text = OfferCatalog::class.java.getResource(resource)?.readText()
                ?: error("Missing classpath resource $resource")
            return OfferCatalog(json.decodeFromString(text))
        }
    }
}

private fun Double.roundTo(decimals: Int): Double {
    val factor = Math.pow(10.0, decimals.toDouble())
    return (this * factor).roundToLong() / factor
}
