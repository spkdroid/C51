package com.check.coupon.ui.offers

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.check.coupon.R
import com.check.coupon.data.repository.NEARBY_RADIUS_KM
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.Offer
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.OfferStore
import com.check.coupon.model.SortOrder
import com.check.coupon.ui.common.OfferImage
import com.check.coupon.ui.common.accent
import com.check.coupon.ui.common.formatCashBack
import com.check.coupon.ui.common.formatDistance
import com.check.coupon.ui.common.labelRes
import com.check.coupon.ui.common.placeholder
import com.check.coupon.ui.common.sharedOfferImage
import com.check.coupon.ui.common.shimmerBrush
import com.check.coupon.ui.location.LocationBanner
import com.check.coupon.ui.location.LocationStatus
import com.check.coupon.ui.location.rememberLocationAccessController
import com.check.coupon.ui.theme.CouponTheme
import com.check.coupon.ui.theme.LocalBrandColors
import kotlin.math.roundToInt

const val OFFER_GRID_TEST_TAG = "offer_grid"
const val SUMMARY_CARD_TEST_TAG = "summary_card"
const val SORT_BUTTON_TEST_TAG = "sort_button"
const val SKELETON_TEST_TAG = "offer_skeleton"

private val ScreenPadding = 16.dp

@Composable
fun OfferListScreen(
    onOfferClick: (offerId: String) -> Unit,
    viewModel: OfferListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val locationAccess = rememberLocationAccessController(onAccessChanged = viewModel::onLocationAccessChanged)
    OfferListContent(
        uiState = uiState,
        onOfferClick = onOfferClick,
        onRefresh = viewModel::refresh,
        onSortOrderChange = viewModel::setSortOrder,
        onRefreshErrorShown = viewModel::refreshErrorShown,
        onAllowLocation = locationAccess::requestPermission,
        onTurnOnLocation = locationAccess::turnOnLocation,
        onCategoryChange = viewModel::setCategory,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferListContent(
    uiState: OfferListUiState,
    onOfferClick: (offerId: String) -> Unit,
    onRefresh: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onRefreshErrorShown: () -> Unit,
    modifier: Modifier = Modifier,
    onAllowLocation: () -> Unit = {},
    onTurnOnLocation: () -> Unit = {},
    onCategoryChange: (OfferCategory?) -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    // A failed refresh with cached data is reported in a snackbar; with no data, the empty state says it.
    val showCachedMessage = uiState.refreshFailed && uiState.offers.isNotEmpty()
    val cachedMessage = stringResource(R.string.refresh_failed_showing_cache)
    LaunchedEffect(showCachedMessage) {
        if (showCachedMessage) {
            snackbarHostState.showSnackbar(cachedMessage)
            onRefreshErrorShown()
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { BrandWordmark() },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !uiState.isRefreshing) {
                        Icon(painterResource(R.drawable.ic_refresh), contentDescription = stringResource(R.string.refresh))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        PullToRefreshBox(
            // While locating, the location card already shows progress; one spinner is enough.
            isRefreshing = uiState.isRefreshing && uiState.locationStatus != LocationStatus.Locating,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            OfferGrid(
                uiState = uiState,
                onOfferClick = onOfferClick,
                onRefresh = onRefresh,
                onSortOrderChange = onSortOrderChange,
                onCategoryChange = onCategoryChange,
                onAllowLocation = onAllowLocation,
                onTurnOnLocation = onTurnOnLocation,
            )
        }
    }
}

@Composable
private fun BrandWordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

@Composable
private fun OfferGrid(
    uiState: OfferListUiState,
    onOfferClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onCategoryChange: (OfferCategory?) -> Unit,
    onAllowLocation: () -> Unit,
    onTurnOnLocation: () -> Unit,
) {
    val gridState = rememberLazyGridState()
    // Lazy grids keep the first visible item in place when items move, so after a re-sort, a new
    // filter, or a refresh that swaps the nearby list for the full catalogue, the new top of the list
    // would be off screen. Scroll up when one of those changes, but not when the screen is recomposed
    // or restored (e.g. coming back from the detail screen).
    val listHead = Triple(uiState.sortOrder, uiState.selectedCategory, uiState.offers.firstOrNull()?.id)
    var appliedListHead by rememberSaveable { mutableStateOf(listHead.toString()) }
    LaunchedEffect(listHead) {
        if (listHead.toString() != appliedListHead) {
            appliedListHead = listHead.toString()
            gridState.scrollToItem(0)
        }
    }

    // Until location access is known (e.g. the permission dialog is open) nothing has been
    // requested yet, so an empty list isn't "no offers" either.
    val settled = !uiState.isRefreshing && uiState.locationStatus != LocationStatus.Unknown
    val showSkeleton = uiState.isLoading || (uiState.offers.isEmpty() && !settled)
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 164.dp),
        contentPadding = PaddingValues(start = ScreenPadding, top = 4.dp, end = ScreenPadding, bottom = bottomInset + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag(OFFER_GRID_TEST_TAG),
    ) {
        if (uiState.summary.offerCount > 0) {
            fullWidthItem("summary") { SummaryCard(summary = uiState.summary, locationStatus = uiState.locationStatus) }
        }
        if (uiState.locationStatus.hasBanner) {
            fullWidthItem("location") {
                LocationBanner(
                    status = uiState.locationStatus,
                    onAllowLocation = onAllowLocation,
                    onTurnOnLocation = onTurnOnLocation,
                    onRetry = onRefresh,
                )
            }
        }
        if (uiState.offers.isNotEmpty()) {
            fullWidthItem("controls") {
                ListControls(
                    offerCount = uiState.offers.size,
                    sortOrder = uiState.sortOrder,
                    categories = uiState.categories,
                    selectedCategory = uiState.selectedCategory,
                    onSortOrderChange = onSortOrderChange,
                    onCategoryChange = onCategoryChange,
                )
            }
        }
        when {
            showSkeleton -> items(count = 6, key = { "skeleton-$it" }) { SkeletonCard() }
            uiState.offers.isEmpty() -> fullWidthItem("empty") {
                EmptyState(locationStatus = uiState.locationStatus, failed = uiState.refreshFailed, onRetry = onRefresh)
            }
            else -> items(uiState.offers, key = { it.id }) { offer ->
                OfferCard(offer = offer, onClick = { onOfferClick(offer.id) }, modifier = Modifier.animateItem())
            }
        }
    }
}

private val LocationStatus.hasBanner: Boolean
    get() = this != LocationStatus.Unknown && this !is LocationStatus.Nearby

private fun LazyGridScope.fullWidthItem(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = key) { content() }

@Composable
private fun SummaryCard(summary: OfferSummary, locationStatus: LocationStatus) {
    val brand = LocalBrandColors.current
    // Describes the list on screen: offers with a nearest store came from a location search, even
    // while a new search is running.
    val nearby = summary.storeCount > 0
    val radiusKm = (locationStatus as? LocationStatus.Nearby)?.radiusKm ?: NEARBY_RADIUS_KM
    val overline = when {
        !nearby -> stringResource(R.string.summary_all_offers)
        summary.city != null -> stringResource(R.string.summary_near_city, summary.city)
        else -> stringResource(R.string.summary_near_you)
    }
    val offers = pluralStringResource(R.plurals.offer_count, summary.offerCount, summary.offerCount)
    val detail = if (nearby) {
        val stores = pluralStringResource(R.plurals.store_count, summary.storeCount, summary.storeCount)
        stringResource(R.string.summary_nearby_detail, offers, stores, radiusKm.roundToInt())
    } else {
        stringResource(R.string.summary_all_detail, offers)
    }
    val amount = formatCashBack(summary.totalCashBack)
    val headline = stringResource(R.string.summary_earn_up_to, amount)
    val styledHeadline = buildAnnotatedString {
        val start = headline.indexOf(amount)
        if (start < 0) {
            append(headline)
        } else {
            append(headline.substring(0, start))
            withStyle(SpanStyle(color = brand.heroAccent)) { append(amount) }
            append(headline.substring(start + amount.length))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(brand.heroStart, brand.heroEnd)), MaterialTheme.shapes.large)
            .testTag(SUMMARY_CARD_TEST_TAG),
    ) {
        // A large, faint brand mark gives the card some character without adding noise.
        Icon(
            painter = painterResource(R.drawable.ic_brand),
            contentDescription = null,
            tint = brand.onHero.copy(alpha = 0.10f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = 28.dp)
                .size(150.dp)
                .rotate(-16f),
        )
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(if (nearby) R.drawable.ic_location_on else R.drawable.ic_brand),
                    contentDescription = null,
                    tint = brand.onHero.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = overline.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = brand.onHero.copy(alpha = 0.85f),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Text(
                text = styledHeadline,
                style = MaterialTheme.typography.headlineSmall,
                color = brand.onHero,
                modifier = Modifier.padding(top = 10.dp),
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = brand.onHero.copy(alpha = 0.85f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ListControls(
    offerCount: Int,
    sortOrder: SortOrder,
    categories: List<CategoryCount>,
    selectedCategory: OfferCategory?,
    onSortOrderChange: (SortOrder) -> Unit,
    onCategoryChange: (OfferCategory?) -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = pluralStringResource(R.plurals.offer_count, offerCount, offerCount),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            SortMenu(selected = sortOrder, onSelect = onSortOrderChange)
        }
        if (categories.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = ScreenPadding),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fullBleed(ScreenPadding),
            ) {
                item(key = "all") {
                    CategoryChip(
                        label = stringResource(R.string.category_all),
                        count = null,
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange(null) },
                    )
                }
                items(categories, key = { it.category.id }) { (category, count) ->
                    CategoryChip(
                        label = stringResource(category.labelRes),
                        count = count,
                        selected = selectedCategory == category,
                        onClick = { onCategoryChange(if (selectedCategory == category) null else category) },
                    )
                }
            }
        }
    }
}

/** Lets a row scroll edge to edge although the grid around it is padded. */
private fun Modifier.fullBleed(padding: Dp) = layout { measurable, constraints ->
    val extra = (padding * 2).roundToPx()
    val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.minWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

@Composable
private fun CategoryChip(label: String, count: Int?, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(label)
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        },
        leadingIcon = if (selected) {
            { Icon(painterResource(R.drawable.ic_check), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        shape = CircleShape,
    )
}

@Composable
private fun SortMenu(selected: SortOrder, onSelect: (SortOrder) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(selected.labelRes)
    val description = stringResource(R.string.sort_menu_description, label)
    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier
                .testTag(SORT_BUTTON_TEST_TAG)
                .semantics { contentDescription = description },
        ) {
            Icon(painterResource(R.drawable.ic_sort), contentDescription = null, modifier = Modifier.size(18.dp))
            Text(label, modifier = Modifier.padding(horizontal = 6.dp))
            Icon(painterResource(R.drawable.ic_expand_more), contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
        ) {
            SortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(order.labelRes),
                            fontWeight = if (order == selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    trailingIcon = if (order == selected) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(order)
                    },
                )
            }
        }
    }
}

private val cardShape = RoundedCornerShape(20.dp)

@Composable
private fun OfferCard(offer: Offer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        OfferImage(
            imageUrl = offer.imageUrl,
            category = offer.category,
            contentDescription = null, // The text below describes the card.
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .sharedOfferImage(offer.id),
        )
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
            CashBackPill(cashBack = offer.cashBack)
            Text(
                text = stringResource(offer.category.labelRes).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = offer.category.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = offer.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
            StoreLine(store = offer.store, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Store name and distance. The name shortens first; the distance always shows. */
@Composable
private fun StoreLine(store: OfferStore?, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Icon(
            painter = painterResource(if (store != null) R.drawable.ic_location_on else R.drawable.ic_store),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        if (store != null) {
            Text(
                text = store.name,
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .weight(1f, fill = false),
            )
            Text(text = " · ${formatDistance(store.distanceKm)}", style = style, color = color, maxLines = 1)
        } else {
            Text(
                text = stringResource(R.string.detail_no_store),
                style = style,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
fun CashBackPill(cashBack: Double, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.cash_back_badge, formatCashBack(cashBack)),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun SkeletonCard() {
    val brush = shimmerBrush()
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(SKELETON_TEST_TAG),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .placeholder(brush),
        )
        Column(Modifier.padding(14.dp)) {
            Box(Modifier.width(76.dp).height(22.dp).placeholder(brush, CircleShape))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(0.9f).height(14.dp).placeholder(brush, CircleShape))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(0.6f).height(14.dp).placeholder(brush, CircleShape))
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth(0.7f).height(10.dp).placeholder(brush, CircleShape))
        }
    }
}

@Composable
private fun EmptyState(locationStatus: LocationStatus, failed: Boolean, onRetry: () -> Unit) {
    val (icon, title, body) = when {
        failed -> Triple(R.drawable.ic_error_outline, stringResource(R.string.error_title), stringResource(R.string.error_body))
        locationStatus is LocationStatus.Nearby -> Triple(
            R.drawable.ic_location_on,
            stringResource(R.string.empty_nearby_title),
            stringResource(R.string.empty_nearby_offers, locationStatus.radiusKm.roundToInt()),
        )
        else -> Triple(R.drawable.ic_brand, stringResource(R.string.empty_title), stringResource(R.string.empty_offers))
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .background(
                    if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    CircleShape,
                ),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp),
        )
        Button(onClick = onRetry, modifier = Modifier.padding(top = 20.dp)) {
            Text(stringResource(R.string.retry))
        }
    }
}

@get:StringRes
private val SortOrder.labelRes: Int
    get() = when (this) {
        SortOrder.FEATURED -> R.string.sort_featured
        SortOrder.NEAREST -> R.string.sort_nearest
        SortOrder.NAME -> R.string.sort_by_name
        SortOrder.CASH_BACK_ASCENDING -> R.string.sort_by_cash_back_ascending
        SortOrder.CASH_BACK_DESCENDING -> R.string.sort_by_cash_back_descending
    }

// --- Previews ------------------------------------------------------------------------------------

private val previewStore = OfferStore("Queen West Market", "Toronto", 1.55)

private val previewOffers = listOf(
    Offer("40408", "Buy 2: Select TRISCUIT Crackers", null, 1.0, previewStore, OfferCategory.SNACKS),
    Offer("39271", "Tide Liquid Detergent", null, 1.0, previewStore, OfferCategory.HOUSEHOLD),
    Offer("41050", "Dove Shower Foam or Dove Men+Care Foaming Body Wash", null, 2.5, previewStore, OfferCategory.PERSONAL_CARE),
    Offer("40809", "Hellmann's made with Avocado oil", null, 1.0, previewStore.copy(name = "Yorkville Grocer", distanceKm = 2.13), OfferCategory.PANTRY),
)

private val previewState = OfferListUiState(
    offers = previewOffers,
    categories = previewOffers.categoryCounts(),
    summary = previewOffers.summary(),
    isLoading = false,
    locationStatus = LocationStatus.Nearby(GeoPoint(43.6532, -79.3832), 25.0),
)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OfferListPreview() {
    CouponTheme { OfferListContent(previewState, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OfferListDarkPreview() {
    CouponTheme(darkTheme = true) { OfferListContent(previewState, {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun OfferListLoadingPreview() {
    CouponTheme { OfferListContent(OfferListUiState(locationStatus = LocationStatus.Locating), {}, {}, {}, {}) }
}

@Preview(showBackground = true)
@Composable
private fun OfferListErrorPreview() {
    CouponTheme {
        OfferListContent(
            OfferListUiState(isLoading = false, refreshFailed = true, locationStatus = LocationStatus.PermissionDenied),
            {}, {}, {}, {},
        )
    }
}
