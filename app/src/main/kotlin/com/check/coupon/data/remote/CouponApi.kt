package com.check.coupon.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * The coupon backend. The endpoint path is kept identical to the original production API
 * (`GET /c51/coupons.php`) so the app works against both the mock server and a real deployment.
 */
interface CouponApi {

    /**
     * All current offers, or, when [latitude] and [longitude] are given, only offers stocked by a
     * store within [radiusKm] of that point, nearest first. Null parameters are left out of the URL.
     */
    @GET("c51/coupons.php")
    suspend fun getCoupons(
        @Query("lat") latitude: Double?,
        @Query("lng") longitude: Double?,
        @Query("radius_km") radiusKm: Double?,
    ): CouponResponse
}
