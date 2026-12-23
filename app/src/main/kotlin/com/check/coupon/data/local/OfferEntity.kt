package com.check.coupon.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offers")
data class OfferEntity(
    @PrimaryKey @ColumnInfo(name = "offer_id") val offerId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "image_url") val imageUrl: String?,
    @ColumnInfo(name = "cash_back") val cashBack: Double,
    /** Index in the server response, so the "featured" order survives a round trip through the cache. */
    @ColumnInfo(name = "position") val position: Int,
    // Added in version 2: the nearest store, filled in when the batch came from a location search.
    @ColumnInfo(name = "store_name") val storeName: String? = null,
    @ColumnInfo(name = "store_city") val storeCity: String? = null,
    @ColumnInfo(name = "distance_km") val distanceKm: Double? = null,
    // Added in version 3.
    @ColumnInfo(name = "category") val category: String? = null,
    @ColumnInfo(name = "store_latitude") val storeLatitude: Double? = null,
    @ColumnInfo(name = "store_longitude") val storeLongitude: Double? = null,
)
