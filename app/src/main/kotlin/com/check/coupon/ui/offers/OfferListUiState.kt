package com.check.coupon.ui.offers

import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.SortOrder
import com.check.coupon.ui.location.LocationStatus

data class OfferListUiState(
    /** The offers to show: filtered by [selectedCategory] and ordered by [sortOrder]. */
    val offers: List<Offer> = emptyList(),
    val sortOrder: SortOrder = SortOrder.FEATURED,
    /** Categories in the current list with how many offers each has, largest first. */
    val categories: List<CategoryCount> = emptyList(),
    /** null means every category. */
    val selectedCategory: OfferCategory? = null,
    /** Totals over the whole list, whatever the filter. */
    val summary: OfferSummary = OfferSummary(),
    /** True until the cache has been read for the first time. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** Set when the last refresh failed; cleared by [OfferListViewModel.refreshErrorShown]. */
    val refreshFailed: Boolean = false,
    val locationStatus: LocationStatus = LocationStatus.Unknown,
)

data class CategoryCount(val category: OfferCategory, val count: Int)

data class OfferSummary(
    val offerCount: Int = 0,
    /** What buying one of everything would earn. */
    val totalCashBack: Double = 0.0,
    /** Distinct nearest stores; 0 when the list isn't from a location search. */
    val storeCount: Int = 0,
    /** The city most of those stores are in. */
    val city: String? = null,
)

internal fun List<Offer>.summary(): OfferSummary {
    val stores = mapNotNull { it.store }
    return OfferSummary(
        offerCount = size,
        totalCashBack = sumOf { it.cashBack },
        storeCount = stores.map { it.name to it.city }.distinct().size,
        city = stores.groupingBy { it.city }.eachCount().maxByOrNull { it.value }?.key,
    )
}

internal fun List<Offer>.categoryCounts(): List<CategoryCount> =
    groupingBy { it.category }.eachCount()
        .map { (category, count) -> CategoryCount(category, count) }
        .sortedWith(compareByDescending<CategoryCount> { it.count }.thenBy { it.category.ordinal })
