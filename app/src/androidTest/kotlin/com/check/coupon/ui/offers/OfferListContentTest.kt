package com.check.coupon.ui.offers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore
import com.check.coupon.model.SortOrder
import com.check.coupon.ui.common.IMAGE_FALLBACK_TEST_TAG
import com.check.coupon.ui.location.LOCATION_BANNER_TEST_TAG
import com.check.coupon.ui.location.LocationStatus
import com.check.coupon.ui.theme.CouponTheme
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class OfferListContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val offers = listOf(
        Offer("40408", "Buy 2: Select TRISCUIT Crackers", null, 1.0, category = OfferCategory.SNACKS),
        Offer("38744", "Dawn", null, 0.5, category = OfferCategory.HOUSEHOLD),
    )
    private val loaded = OfferListUiState(
        offers = offers,
        categories = listOf(CategoryCount(OfferCategory.SNACKS, 1), CategoryCount(OfferCategory.HOUSEHOLD, 1)),
        summary = offers.summary(),
        isLoading = false,
        locationStatus = LocationStatus.PermissionDenied,
    )
    private val toronto = LocationStatus.Nearby(GeoPoint(43.65, -79.38), 25.0)

    @Test
    fun showsOffersAndReportsClicks() {
        var clicked: String? = null
        setContent(loaded, onOfferClick = { clicked = it })

        composeRule.onNodeWithText("Dawn").assertIsDisplayed()
        composeRule.onNodeWithText("$0.50 back").assertIsDisplayed()
        composeRule.onNodeWithText("Dawn").performClick()

        assertEquals("38744", clicked)
    }

    @Test
    fun sortMenuReportsTheChosenOrder() {
        var chosen: SortOrder? = null
        setContent(loaded, onSortOrderChange = { chosen = it })

        composeRule.onNodeWithTag(SORT_BUTTON_TEST_TAG).performClick()
        composeRule.onNodeWithText("Cash back (high to low)").performClick()

        assertEquals(SortOrder.CASH_BACK_DESCENDING, chosen)
    }

    @Test
    fun categoryChipsReportTheFilter() {
        val chosen = mutableListOf<OfferCategory?>()
        setContent(loaded.copy(selectedCategory = OfferCategory.SNACKS), onCategoryChange = { chosen += it })

        composeRule.onNodeWithText("Household").performClick()
        composeRule.onNodeWithText("All").performClick()

        assertEquals(listOf(OfferCategory.HOUSEHOLD, null), chosen)
    }

    @Test
    fun summaryCardShowsWhatTheListIsWorth() {
        val nearby = offers.map { it.copy(store = OfferStore("Queen West Market", "Toronto", 1.55)) }
        setContent(loaded.copy(offers = nearby, summary = nearby.summary(), locationStatus = toronto))

        composeRule.onNodeWithTag(SUMMARY_CARD_TEST_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("NEAR TORONTO").assertIsDisplayed()
        composeRule.onNodeWithText("Earn up to $1.50").assertIsDisplayed()
        composeRule.onNodeWithText("2 offers at 1 store within 25 km").assertIsDisplayed()
    }

    @Test
    fun summaryCardWithoutLocationCoversEveryOffer() {
        setContent(loaded)

        composeRule.onNodeWithText("ALL OFFERS").assertIsDisplayed()
        composeRule.onNodeWithText("2 offers available").assertIsDisplayed()
    }

    @Test
    fun showsTheNearestStoreOnEachCard() {
        val nearby = offers.map { it.copy(store = OfferStore("Queen West Market", "Toronto", 1.55)) }
        setContent(loaded.copy(offers = nearby, summary = nearby.summary(), locationStatus = toronto))

        composeRule.onAllNodesWithText("Queen West Market").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText(" · 1.6 km").onFirst().assertIsDisplayed()
        // Nearby offers need no explanation, so there's no location card.
        composeRule.onNodeWithTag(LOCATION_BANNER_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun cardsWithoutAnImageShowTheCategoryInstead() {
        setContent(loaded)

        composeRule.onAllNodesWithTag(IMAGE_FALLBACK_TEST_TAG, useUnmergedTree = true).onFirst().assertExists()
    }

    @Test
    fun errorStateOffersToTryAgain() {
        var refreshes = 0
        setContent(
            OfferListUiState(isLoading = false, refreshFailed = true, locationStatus = LocationStatus.PermissionDenied),
            onRefresh = { refreshes++ },
        )

        composeRule.onNodeWithText("Couldn't load offers").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()

        assertEquals(1, refreshes)
    }

    @Test
    fun emptyNearbyResultSaysSo() {
        setContent(OfferListUiState(isLoading = false, locationStatus = toronto))

        composeRule.onNodeWithText("No offers nearby").assertIsDisplayed()
        composeRule.onNodeWithText("None of the stores within 25 km have offers right now.").assertIsDisplayed()
    }

    @Test
    fun skeletonInsteadOfAnEmptyStateWhileLocationAccessIsUnknown() {
        setContent(OfferListUiState(isLoading = false, locationStatus = LocationStatus.Unknown))

        composeRule.onAllNodesWithTag(SKELETON_TEST_TAG).onFirst().assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
    }

    private fun setContent(
        state: OfferListUiState,
        onOfferClick: (String) -> Unit = {},
        onRefresh: () -> Unit = {},
        onSortOrderChange: (SortOrder) -> Unit = {},
        onCategoryChange: (OfferCategory?) -> Unit = {},
    ) {
        composeRule.setContent {
            CouponTheme {
                OfferListContent(
                    uiState = state,
                    onOfferClick = onOfferClick,
                    onRefresh = onRefresh,
                    onSortOrderChange = onSortOrderChange,
                    onRefreshErrorShown = {},
                    onCategoryChange = onCategoryChange,
                )
            }
        }
    }
}
