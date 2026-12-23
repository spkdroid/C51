package com.check.coupon.data

import com.check.coupon.data.local.OfferEntity
import com.check.coupon.data.remote.OfferDto
import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore

fun OfferDto.toEntity(position: Int) = OfferEntity(
    offerId = offerId,
    name = name,
    imageUrl = imageUrl,
    cashBack = cashBack,
    position = position,
    storeName = nearestStore?.name,
    storeCity = nearestStore?.city,
    distanceKm = nearestStore?.distanceKm,
    category = category,
    storeLatitude = nearestStore?.latitude,
    storeLongitude = nearestStore?.longitude,
)

fun OfferEntity.toModel() = Offer(
    id = offerId,
    name = name,
    imageUrl = imageUrl,
    cashBack = cashBack,
    category = OfferCategory.fromId(category),
    store = if (storeName != null && storeCity != null && distanceKm != null) {
        OfferStore(
            name = storeName,
            city = storeCity,
            distanceKm = distanceKm,
            latitude = storeLatitude,
            longitude = storeLongitude,
        )
    } else {
        null
    },
)
