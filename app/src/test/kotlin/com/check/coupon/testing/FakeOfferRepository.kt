package com.check.coupon.testing

import com.check.coupon.data.repository.OfferRepository
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeOfferRepository(initial: List<Offer> = emptyList()) : OfferRepository {

    private val offers = MutableStateFlow(initial)

    /** What the next [refresh] call does given the requested location: write these offers, or throw. */
    var nextRefresh: (near: GeoPoint?) -> List<Offer> = { offers.value }

    /** When set, [refresh] suspends until this completes, to observe the refreshing state. */
    var refreshGate: CompletableDeferred<Unit>? = null

    /**
     * When true, [refresh] returns before [observeOffers] emits the new list, the way Room's
     * invalidation notifies observers a moment after the write. [publishPending] delivers it.
     */
    var publishLate = false
    private var pending: List<Offer>? = null

    /** The `near` argument of every refresh, in call order. */
    val refreshLocations = mutableListOf<GeoPoint?>()

    val refreshCount get() = refreshLocations.size

    override fun observeOffers(): Flow<List<Offer>> = offers

    override fun observeOffer(offerId: String): Flow<Offer?> = offers.map { list -> list.firstOrNull { it.id == offerId } }

    override suspend fun refresh(near: GeoPoint?): Int {
        refreshLocations += near
        refreshGate?.await()
        val result = nextRefresh(near)
        if (publishLate) pending = result else offers.value = result
        return result.size
    }

    fun publishPending() {
        offers.value = checkNotNull(pending) { "No refresh is waiting to be published" }
        pending = null
    }
}
