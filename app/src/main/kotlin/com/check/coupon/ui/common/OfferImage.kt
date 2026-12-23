package com.check.coupon.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.check.coupon.R
import com.check.coupon.model.OfferCategory
import com.check.coupon.ui.theme.LocalBrandColors

const val IMAGE_FALLBACK_TEST_TAG = "offer_image_fallback"

/**
 * The offer's product image. If there's no URL or it can't be loaded (offline with an empty image
 * cache, say), a drawing for the offer's category stands in, so a card is never blank.
 */
@Composable
fun OfferImage(
    imageUrl: String?,
    category: OfferCategory,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    var failed by remember(imageUrl) { mutableStateOf(imageUrl == null) }
    // The tiles are light by design; in dark theme they're toned down so they don't glare.
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(LocalBrandColors.current.imageBackdrop),
    ) {
        if (failed) {
            ImageFallback(category)
        } else {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                colorFilter = if (darkTheme) DarkThemeDim else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

private val DarkThemeDim = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToScale(0.86f, 0.86f, 0.86f, 1f) },
)

@Composable
private fun ImageFallback(category: OfferCategory) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(category.accent.copy(alpha = 0.10f))
            .testTag(IMAGE_FALLBACK_TEST_TAG),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                tint = category.accent,
                modifier = Modifier.size(28.dp),
            )
        }
        Text(
            text = stringResource(category.labelRes),
            style = MaterialTheme.typography.labelMedium,
            color = category.accent,
            // Decorative: the card already names the category.
            modifier = Modifier
                .padding(top = 8.dp)
                .clearAndSetSemantics {},
        )
    }
}
