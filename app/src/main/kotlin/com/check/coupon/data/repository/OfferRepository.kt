package com.check.coupon.data.repository

import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import kotlinx.coroutines.flow.Flow

/** How far from the user a store may be for its offers to count as "near you". */
const val NEARBY_RADIUS_KM = 25.0

/**
 * Offline-first source of offers: the local cache is the single source of truth and
 * [refresh] updates it from the network.
 */
interface OfferRepository {

    /** Emits the cached offers in server order, and again every time the cache changes. */
    fun observeOffers(): Flow<List<Offer>>

    /** Emits the cached offer with [offerId], or `null` if it is not in the cache. */
    fun observeOffer(offerId: String): Flow<Offer?>

    /**
     * Downloads the latest offers and replaces the cache with them: those stocked within
     * [NEARBY_RADIUS_KM] of [near], or every offer when [near] is `null`.
     *
     * @return how many offers the cache now holds
     * @throws java.io.IOException on connectivity problems
     * @throws retrofit2.HttpException on a non-2xx response
     * @throws kotlinx.serialization.SerializationException on a malformed body
     */
    suspend fun refresh(near: GeoPoint? = null): Int
}
