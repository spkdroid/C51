package com.check.coupon.ui.location

import com.check.coupon.model.GeoPoint

/** Whether the app may use the device location right now, as reported by the UI. */
enum class LocationAccess {
    /** Location permission granted and the device's location setting is on. */
    GRANTED,

    /** The user hasn't granted location permission (or revoked it). */
    PERMISSION_DENIED,

    /** Permission granted, but location is switched off in the device settings. */
    SERVICES_OFF,
}

/** What the offer list knows about the location its offers are for. */
sealed interface LocationStatus {
    /** Waiting for the UI to report [LocationAccess] (for example, the permission dialog is open). */
    data object Unknown : LocationStatus

    /** Access is granted and the app is waiting for a location fix. */
    data object Locating : LocationStatus

    /** The offers shown are the ones stocked near [point]. */
    data class Nearby(val point: GeoPoint, val radiusKm: Double) : LocationStatus

    data object PermissionDenied : LocationStatus

    data object ServicesOff : LocationStatus

    /** Access is granted but no fix arrived in time, so every offer is shown. */
    data object Unavailable : LocationStatus
}
