package com.check.coupon.model

/** A cash back offer as the UI sees it, independent of the network and database formats. */
data class Offer(
    val id: String,
    val name: String,
    val imageUrl: String?,
    val cashBack: Double,
    /** The closest store stocking the offer; only known when offers were searched by location. */
    val store: OfferStore? = null,
    val category: OfferCategory = OfferCategory.OTHER,
)

data class OfferStore(
    val name: String,
    val city: String,
    val distanceKm: Double,
    /** The store's position, for directions. Missing from caches written before database version 3. */
    val latitude: Double? = null,
    val longitude: Double? = null,
)

/** What kind of product an offer is for. The server sends the [id]; anything unknown is [OTHER]. */
enum class OfferCategory(val id: String) {
    PANTRY("pantry"),
    SNACKS("snacks"),
    HEALTH("health"),
    HOUSEHOLD("household"),
    PERSONAL_CARE("personal_care"),
    OTHER("other"),
    ;

    companion object {
        fun fromId(id: String?): OfferCategory = entries.firstOrNull { it.id == id } ?: OTHER
    }
}
