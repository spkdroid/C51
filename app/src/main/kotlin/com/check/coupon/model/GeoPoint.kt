package com.check.coupon.model

import kotlin.math.roundToLong

data class GeoPoint(val latitude: Double, val longitude: Double) {

    /**
     * The point with its coordinates rounded to [decimals] places. Three places is roughly 100 m,
     * plenty for finding nearby stores, so the app never sends more precision than it needs.
     */
    fun rounded(decimals: Int = 3): GeoPoint {
        val factor = Math.pow(10.0, decimals.toDouble())
        return GeoPoint((latitude * factor).roundToLong() / factor, (longitude * factor).roundToLong() / factor)
    }
}
