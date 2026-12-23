package com.check.coupon.ui.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object OfferListRoute : NavKey

@Serializable
data class OfferDetailRoute(val offerId: String) : NavKey
