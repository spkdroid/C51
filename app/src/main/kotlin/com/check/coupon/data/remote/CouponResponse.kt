package com.check.coupon.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Wire format of `GET /c51/coupons.php`. */
@Serializable
data class CouponResponse(
    @SerialName("batch_id") val batchId: Int? = null,
    @SerialName("offers") val offers: List<OfferDto> = emptyList(),
)

@Serializable
data class OfferDto(
    @SerialName("offer_id") val offerId: String,
    @SerialName("name") val name: String,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("cash_back") val cashBack: Double = 0.0,
    /** Only present in responses to a location search. */
    @SerialName("nearest_store") val nearestStore: StoreDto? = null,
    /** Missing from the original API; unknown or missing ids show as "Other". */
    @SerialName("category") val category: String? = null,
)

@Serializable
data class StoreDto(
    @SerialName("store_id") val storeId: String,
    @SerialName("name") val name: String,
    @SerialName("city") val city: String,
    @SerialName("distance_km") val distanceKm: Double,
    @SerialName("latitude") val latitude: Double? = null,
    @SerialName("longitude") val longitude: Double? = null,
)
