package com.check.coupon.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.check.coupon.R
import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore
import com.check.coupon.ui.common.OfferImage
import com.check.coupon.ui.common.accent
import com.check.coupon.ui.common.formatCashBack
import com.check.coupon.ui.common.formatDistance
import com.check.coupon.ui.common.labelRes
import com.check.coupon.ui.common.sharedOfferImage
import com.check.coupon.ui.theme.CouponTheme

const val DIRECTIONS_BUTTON_TEST_TAG = "directions_button"

@Composable
fun OfferDetailScreen(
    viewModel: OfferDetailViewModel,
    onNavigateUp: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    OfferDetailContent(uiState = uiState, onNavigateUp = onNavigateUp)
}

@Composable
fun OfferDetailContent(
    uiState: OfferDetailUiState,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.share_via)
    val offer = (uiState as? OfferDetailUiState.Success)?.offer
    val cashBack = offer?.let { stringResource(R.string.cash_back_label, formatCashBack(it.cashBack)) }
    val offerIdLabel = offer?.let { stringResource(R.string.offer_id_label, it.id) }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.surface,
        bottomBar = {
            if (offer != null && cashBack != null && offerIdLabel != null) {
                ShareBar(onShare = { context.shareOffer(offer, cashBack, offerIdLabel, shareTitle) })
            }
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (uiState) {
                OfferDetailUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                OfferDetailUiState.NotFound -> Text(
                    text = stringResource(R.string.offer_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                )
                is OfferDetailUiState.Success -> OfferDetails(uiState.offer)
            }
            // Over the hero image, so it stays reachable before the image loads and on errors.
            RoundIconButton(
                icon = R.drawable.ic_arrow_back,
                contentDescription = stringResource(R.string.navigate_up),
                onClick = onNavigateUp,
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(12.dp),
            )
        }
    }
}

@Composable
private fun OfferDetails(offer: Offer) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
        ) {
            OfferImage(
                imageUrl = offer.imageUrl,
                category = offer.category,
                contentDescription = offer.name,
                modifier = Modifier
                    .fillMaxSize()
                    .sharedOfferImage(offer.id),
            )
            if (isSystemInDarkTheme()) {
                // Keeps the light status bar icons readable over the pale product artwork.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent))),
                )
            }
        }

        // The content sheet slides up over the bottom of the image.
        Column(
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .offset(y = (-24).dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .padding(start = 20.dp, end = 20.dp, top = 24.dp),
        ) {
            Column {
                CategoryTag(offer.category)
                Text(
                    text = offer.name,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            EarnCard(offer.cashBack)
            StoreCard(offer.store)
            DetailsSection(offer)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun CategoryTag(category: OfferCategory) {
    Surface(
        shape = CircleShape,
        color = category.accent.copy(alpha = 0.12f),
        contentColor = category.accent,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(category.accent, CircleShape),
            )
            Text(
                text = stringResource(category.labelRes),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}

@Composable
private fun EarnCard(cashBack: Double) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box {
            Icon(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 16.dp)
                    .size(112.dp),
            )
            Column(Modifier.padding(20.dp)) {
                Text(stringResource(R.string.detail_you_earn), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = formatCashBack(cashBack),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = stringResource(R.string.detail_cash_back_caption),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun StoreCard(store: OfferStore?) {
    val context = LocalContext.current
    val noMapsApp = stringResource(R.string.no_maps_app)
    OutlinedCard(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(16.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_store),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp),
            ) {
                if (store != null) {
                    Text(
                        text = stringResource(R.string.detail_nearest_store).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(store.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 2.dp))
                    Text(
                        text = stringResource(R.string.detail_store_distance, store.city, formatDistance(store.distanceKm)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(stringResource(R.string.detail_no_store), style = MaterialTheme.typography.titleSmall)
                }
            }
            if (store?.latitude != null && store.longitude != null) {
                FilledTonalButton(
                    onClick = {
                        if (!context.openDirections(store.latitude, store.longitude, store.name)) {
                            Toast.makeText(context, noMapsApp, Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                    modifier = Modifier.testTag(DIRECTIONS_BUTTON_TEST_TAG),
                ) {
                    Icon(painterResource(R.drawable.ic_directions), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Text(stringResource(R.string.directions), modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
                }
            }
        }
    }
}

@Composable
private fun DetailsSection(offer: Offer) {
    Column {
        Text(stringResource(R.string.detail_section_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        DetailRow(stringResource(R.string.detail_cash_back), formatCashBack(offer.cashBack))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        DetailRow(stringResource(R.string.detail_category), stringResource(offer.category.labelRes))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        DetailRow(stringResource(R.string.detail_offer_id), "#${offer.id}")
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ShareBar(onShare: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 8.dp,
    ) {
        Button(
            onClick = onShare,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Icon(painterResource(R.drawable.ic_share), contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Text(stringResource(R.string.share_offer), modifier = Modifier.padding(start = ButtonDefaults.IconSpacing))
        }
    }
}

@Composable
private fun RoundIconButton(icon: Int, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.92f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier,
    ) {
        Icon(painterResource(icon), contentDescription = contentDescription)
    }
}

private fun Context.shareOffer(offer: Offer, cashBack: String, offerIdLabel: String, chooserTitle: String) {
    val where = offer.store?.let { "${it.name}, ${it.city}" }
    val text = listOfNotNull(offer.name, cashBack, where, offerIdLabel).joinToString("\n")
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, offer.name)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, chooserTitle))
}

/** Opens the store in a maps app (or the browser). Returns false when nothing can handle it. */
private fun Context.openDirections(latitude: Double, longitude: Double, label: String): Boolean {
    val geo = "geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})".toUri()
    val web = "https://www.google.com/maps/dir/?api=1&destination=$latitude,$longitude".toUri()
    for (uri in listOf(geo, web)) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            return true
        } catch (_: ActivityNotFoundException) {
            // try the next one
        }
    }
    return false
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun OfferDetailPreview() {
    CouponTheme {
        OfferDetailContent(
            uiState = OfferDetailUiState.Success(
                Offer(
                    "41050",
                    "Dove Shower Foam or Dove Men+Care Foaming Body Wash",
                    null,
                    2.5,
                    OfferStore("Queen West Market", "Toronto", 1.55, 43.6472, -79.4006),
                    OfferCategory.PERSONAL_CARE,
                ),
            ),
            onNavigateUp = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 1000)
@Composable
private fun OfferDetailDarkPreview() {
    CouponTheme(darkTheme = true) {
        OfferDetailContent(
            uiState = OfferDetailUiState.Success(Offer("40408", "Buy 2: Select TRISCUIT Crackers", null, 1.0, category = OfferCategory.SNACKS)),
            onNavigateUp = {},
        )
    }
}
