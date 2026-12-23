package com.check.coupon.testing

import com.check.coupon.data.location.LocationProvider
import com.check.coupon.model.GeoPoint
import kotlinx.coroutines.CompletableDeferred

class FakeLocationProvider(var location: GeoPoint? = null) : LocationProvider {

    /** When set, [currentLocation] suspends until this completes, like a slow GPS fix. */
    var fixGate: CompletableDeferred<Unit>? = null

    var requests = 0
        private set

    override suspend fun currentLocation(): GeoPoint? {
        requests++
        fixGate?.await()
        return location
    }
}
