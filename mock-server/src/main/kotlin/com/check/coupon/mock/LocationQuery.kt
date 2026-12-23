package com.check.coupon.mock

import io.ktor.http.Parameters

const val DEFAULT_RADIUS_KM = 25.0
const val MAX_RADIUS_KM = 500.0

/** The optional `lat`, `lng` and `radius_km` query parameters of the coupons endpoint. */
sealed interface LocationQuery {
    /** No location given: the original, location-agnostic behaviour. */
    data object None : LocationQuery
    data class Valid(val area: SearchArea) : LocationQuery
    data class Invalid(val message: String) : LocationQuery

    companion object {
        fun parse(parameters: Parameters): LocationQuery {
            val latText = parameters["lat"]
            val lngText = parameters["lng"]
            val radiusText = parameters["radius_km"]

            if (latText == null && lngText == null) {
                return if (radiusText == null) None else Invalid("radius_km needs lat and lng")
            }
            if (latText == null || lngText == null) return Invalid("lat and lng must be given together")

            val lat = latText.toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
                ?: return Invalid("lat must be a number between -90 and 90")
            val lng = lngText.toDoubleOrNull()?.takeIf { it in -180.0..180.0 }
                ?: return Invalid("lng must be a number between -180 and 180")
            val radius = if (radiusText == null) {
                DEFAULT_RADIUS_KM
            } else {
                radiusText.toDoubleOrNull()?.takeIf { it > 0 && it <= MAX_RADIUS_KM }
                    ?: return Invalid("radius_km must be greater than 0 and at most $MAX_RADIUS_KM")
            }
            return Valid(SearchArea(latitude = lat, longitude = lng, radiusKm = radius))
        }
    }
}
