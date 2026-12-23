package com.check.coupon.data.location

import com.check.coupon.model.GeoPoint

/** Where the device is. Permission and location settings are the UI's job; see ui/location. */
interface LocationProvider {

    /** A recent location fix, or `null` if there is no permission, location is off, or no fix arrives in time. */
    suspend fun currentLocation(): GeoPoint?
}
