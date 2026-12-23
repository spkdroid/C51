package com.check.coupon.data.repository

import com.check.coupon.data.local.OfferDao
import com.check.coupon.data.remote.CouponApi
import com.check.coupon.data.toEntity
import com.check.coupon.data.toModel
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultOfferRepository @Inject constructor(
    private val api: CouponApi,
    private val offerDao: OfferDao,
) : OfferRepository {

    override fun observeOffers(): Flow<List<Offer>> =
        offerDao.observeAll()
            .map { entities -> entities.map { it.toModel() } }
            .distinctUntilChanged()

    override fun observeOffer(offerId: String): Flow<Offer?> =
        offerDao.observeById(offerId)
            .map { it?.toModel() }
            .distinctUntilChanged()

    // Retrofit and Room suspend functions are main-safe, so no dispatcher switch is needed here.
    override suspend fun refresh(near: GeoPoint?): Int {
        val point = near?.rounded()
        val response = api.getCoupons(
            latitude = point?.latitude,
            longitude = point?.longitude,
            radiusKm = point?.let { NEARBY_RADIUS_KM },
        )
        offerDao.replaceAll(response.offers.mapIndexed { index, dto -> dto.toEntity(position = index) })
        return response.offers.size
    }
}
