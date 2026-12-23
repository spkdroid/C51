package com.check.coupon.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Set by the navigation host so the offer image can move from the card to the detail screen. Both are
 * null in previews and UI tests, where screens are shown on their own; the image then just appears.
 */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Ties the offer's image on the list to the same image on the detail screen. */
@Composable
fun Modifier.sharedOfferImage(offerId: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    return with(shared) {
        this@sharedOfferImage.sharedElement(
            sharedContentState = rememberSharedContentState(key = "offer-image-$offerId"),
            animatedVisibilityScope = visibility,
        )
    }
}
