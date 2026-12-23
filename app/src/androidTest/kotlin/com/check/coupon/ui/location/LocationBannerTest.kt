package com.check.coupon.ui.location

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.check.coupon.model.GeoPoint
import com.check.coupon.ui.theme.CouponTheme
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class LocationBannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var allowClicks = 0
    private var turnOnClicks = 0
    private var retryClicks = 0

    private fun show(status: LocationStatus) {
        composeRule.setContent {
            CouponTheme {
                LocationBanner(
                    status = status,
                    onAllowLocation = { allowClicks++ },
                    onTurnOnLocation = { turnOnClicks++ },
                    onRetry = { retryClicks++ },
                )
            }
        }
    }

    @Test
    fun nearbyShowsNothing() {
        // The summary card above the list already says the offers are nearby.
        show(LocationStatus.Nearby(GeoPoint(43.65, -79.38), 25.0))
        composeRule.onNodeWithTag(LOCATION_BANNER_TEST_TAG).assertDoesNotExist()
    }

    @Test
    fun locatingSaysSo() {
        show(LocationStatus.Locating)
        composeRule.onNodeWithText("Finding offers near you…").assertIsDisplayed()
    }

    @Test
    fun permissionDeniedOffersToAllowLocation() {
        show(LocationStatus.PermissionDenied)
        composeRule.onNodeWithText("See offers near you").assertIsDisplayed()
        composeRule.onNodeWithText("Allow location to find stores within 25 km. You're seeing every offer for now.").assertIsDisplayed()
        composeRule.onNodeWithText("Allow").performClick()
        assertEquals(1, allowClicks)
    }

    @Test
    fun servicesOffOffersToTurnLocationOn() {
        show(LocationStatus.ServicesOff)
        composeRule.onNodeWithText("Turn on").performClick()
        assertEquals(1, turnOnClicks)
    }

    @Test
    fun unavailableOffersToTryAgain() {
        show(LocationStatus.Unavailable)
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun unknownShowsNothing() {
        show(LocationStatus.Unknown)
        composeRule.onNodeWithTag(LOCATION_BANNER_TEST_TAG).assertDoesNotExist()
    }
}
