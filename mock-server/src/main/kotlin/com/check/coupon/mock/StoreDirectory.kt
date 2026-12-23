package com.check.coupon.mock

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Store(
    @SerialName("store_id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("city") val city: String,
    @SerialName("latitude") val latitude: Double,
    @SerialName("longitude") val longitude: Double,
    @SerialName("offer_ids") val offerIds: List<String>,
) {
    val point: GeoPoint get() = GeoPoint(latitude, longitude)
}

@Serializable
data class StoreList(@SerialName("stores") val stores: List<Store>)

/** Which stores carry which offers, loaded from `stores.json`. */
class StoreDirectory(val stores: List<Store>) {

    /**
     * For every offer stocked within [radiusKm] of [point], the closest store that stocks it and
     * its distance in kilometres.
     */
    fun nearestStoreByOffer(point: GeoPoint, radiusKm: Double): Map<String, Pair<Store, Double>> {
        val result = mutableMapOf<String, Pair<Store, Double>>()
        for (store in stores) {
            val distance = distanceKm(point, store.point)
            if (distance > radiusKm) continue
            for (offerId in store.offerIds) {
                val current = result[offerId]
                if (current == null || distance < current.second) result[offerId] = store to distance
            }
        }
        return result
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun load(resource: String = "/stores.json"): StoreDirectory {
            val text = StoreDirectory::class.java.getResource(resource)?.readText()
                ?: error("Missing classpath resource $resource")
            return StoreDirectory(json.decodeFromString<StoreList>(text).stores)
        }
    }
}
