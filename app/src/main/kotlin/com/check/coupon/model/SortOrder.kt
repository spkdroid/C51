package com.check.coupon.model

/** How the offer list is ordered. [FEATURED] keeps the order the server returned. */
enum class SortOrder {
    FEATURED,
    NEAREST,
    NAME,
    CASH_BACK_ASCENDING,
    CASH_BACK_DESCENDING,
}

fun List<Offer>.sortedWith(order: SortOrder): List<Offer> = when (order) {
    SortOrder.FEATURED -> this
    // Offers without a store (a search made without location) keep their order at the end.
    SortOrder.NEAREST -> sortedBy { it.store?.distanceKm ?: Double.MAX_VALUE }
    SortOrder.NAME -> sortedBy { it.name.lowercase() }
    SortOrder.CASH_BACK_ASCENDING -> sortedBy { it.cashBack }
    SortOrder.CASH_BACK_DESCENDING -> sortedByDescending { it.cashBack }
}
