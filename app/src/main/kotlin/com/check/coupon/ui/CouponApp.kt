package com.check.coupon.ui

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import com.check.coupon.ui.common.LocalNavAnimatedVisibilityScope
import com.check.coupon.ui.common.LocalSharedTransitionScope
import com.check.coupon.ui.detail.OfferDetailScreen
import com.check.coupon.ui.detail.OfferDetailViewModel
import com.check.coupon.ui.navigation.OfferDetailRoute
import com.check.coupon.ui.navigation.OfferListRoute
import com.check.coupon.ui.offers.OfferListScreen

/**
 * Root composable: a Navigation 3 back stack of the two screens. The shared transition layout lets
 * an offer's image move from its card to the top of the detail screen, and back on predictive back.
 */
@Composable
fun CouponApp() {
    val backStack = rememberNavBackStack(OfferListRoute)

    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    // Scopes each ViewModel to its back stack entry, so it is cleared when the entry is popped.
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = entryProvider {
                    entry<OfferListRoute> {
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides LocalNavAnimatedContentScope.current) {
                            OfferListScreen(onOfferClick = { offerId -> backStack.add(OfferDetailRoute(offerId)) })
                        }
                    }
                    entry<OfferDetailRoute> { route ->
                        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides LocalNavAnimatedContentScope.current) {
                            OfferDetailScreen(
                                viewModel = hiltViewModel<OfferDetailViewModel, OfferDetailViewModel.Factory>(
                                    creationCallback = { factory -> factory.create(route.offerId) },
                                ),
                                onNavigateUp = { backStack.removeLastOrNull() },
                            )
                        }
                    }
                },
            )
        }
    }
}
