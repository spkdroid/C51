package com.check.coupon.testing

import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore

val triscuit = Offer("40408", "Buy 2: Select TRISCUIT Crackers", "http://img/40408.png", 1.0, category = OfferCategory.SNACKS)
val tide = Offer("39271", "Tide Liquid Detergent", "http://img/39271.png", 1.0, category = OfferCategory.HOUSEHOLD)
val dawn = Offer("38744", "Dawn", "http://img/38744.png", 0.5, category = OfferCategory.HOUSEHOLD)
val dove = Offer("41050", "Dove Shower Foam or Dove Men+Care Foaming Body Wash", "http://img/41050.png", 2.5, category = OfferCategory.PERSONAL_CARE)

val sampleOffers = listOf(triscuit, tide, dawn, dove)

val torontoCityHall = GeoPoint(43.6532, -79.3832)

private val queenWest = OfferStore("Queen West Market", "Toronto", 1.55)
private val yorkville = OfferStore("Yorkville Grocer", "Toronto", 2.13)

/** What the mock server returns near Toronto city hall, nearest store first. */
val torontoOffers = listOf(
    triscuit.copy(store = queenWest),
    tide.copy(store = queenWest),
    dove.copy(store = yorkville),
)
