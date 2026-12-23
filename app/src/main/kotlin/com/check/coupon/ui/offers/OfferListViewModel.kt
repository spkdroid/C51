package com.check.coupon.ui.offers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.check.coupon.data.location.LocationProvider
import com.check.coupon.data.repository.NEARBY_RADIUS_KM
import com.check.coupon.data.repository.OfferRepository
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.SortOrder
import com.check.coupon.model.sortedWith
import com.check.coupon.ui.location.LocationAccess
import com.check.coupon.ui.location.LocationStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

/**
 * Offer list state. Offers are loaded once the UI reports whether location may be used
 * ([onLocationAccessChanged]); with access, only offers stocked near the device are fetched,
 * otherwise every offer is.
 */
@HiltViewModel
class OfferListViewModel @Inject constructor(
    private val repository: OfferRepository,
    private val locationProvider: LocationProvider,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val sortOrder = savedStateHandle.getStateFlow(KEY_SORT_ORDER, SortOrder.FEATURED)
    private val isRefreshing = MutableStateFlow(false)
    private val refreshFailed = MutableStateFlow(false)
    private val locationStatus = MutableStateFlow<LocationStatus>(LocationStatus.Unknown)
    private var locationAccess: LocationAccess? = null
    private var refreshJob: Job? = null

    // Shared so a refresh can wait for the exact stream the UI renders (see startRefresh).
    private val offers = repository.observeOffers()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val selectedCategory = savedStateHandle.getStateFlow<String?>(KEY_CATEGORY, null)

    private val listState = combine(offers, sortOrder, selectedCategory) { offers, sortOrder, categoryId ->
        val categories = offers.categoryCounts()
        // A filter that matches nothing in the current list (say, after moving to another city)
        // shows everything rather than an empty screen.
        val selected = OfferCategory.entries.firstOrNull { it.id == categoryId }
            ?.takeIf { category -> categories.any { it.category == category } }
        OfferListUiState(
            offers = offers.filter { selected == null || it.category == selected }.sortedWith(sortOrder),
            sortOrder = sortOrder,
            categories = categories,
            selectedCategory = selected,
            summary = offers.summary(),
            isLoading = false,
        )
    }

    val uiState: StateFlow<OfferListUiState> = combine(
        listState,
        isRefreshing,
        refreshFailed,
        locationStatus,
    ) { list, isRefreshing, refreshFailed, locationStatus ->
        list.copy(isRefreshing = isRefreshing, refreshFailed = refreshFailed, locationStatus = locationStatus)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OfferListUiState(),
    )

    /**
     * Called by the UI whenever location permission or the device location setting may have
     * changed (first launch, after a dialog, on resume). Reloads only when access actually changed.
     */
    fun onLocationAccessChanged(access: LocationAccess) {
        if (access == locationAccess) return
        locationAccess = access
        restartRefresh()
    }

    /** Refreshes from the network; ignored while a refresh is already running. */
    fun refresh() {
        if (refreshJob?.isActive == true) return
        startRefresh()
    }

    /**
     * Cancels any in-flight refresh and starts a new one. For when the conditions of the running
     * request changed, such as location access having just been granted.
     */
    fun restartRefresh() {
        refreshJob?.cancel()
        startRefresh()
    }

    fun refreshErrorShown() {
        refreshFailed.value = false
    }

    fun setSortOrder(order: SortOrder) {
        savedStateHandle[KEY_SORT_ORDER] = order
    }

    /** Shows only offers in [category], or every offer when it's null. */
    fun setCategory(category: OfferCategory?) {
        savedStateHandle[KEY_CATEGORY] = category?.id
    }

    private fun startRefresh() {
        isRefreshing.value = true
        // Started lazily so refreshJob is assigned before the body runs: viewModelScope uses
        // Dispatchers.Main.immediate, which would otherwise run it inline.
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val near = when (locationAccess) {
                LocationAccess.GRANTED -> {
                    locationStatus.value = LocationStatus.Locating
                    locationProvider.currentLocation()
                }
                else -> null
            }
            locationStatus.value = when (locationAccess) {
                null -> LocationStatus.Unknown
                LocationAccess.GRANTED -> near?.let { LocationStatus.Nearby(it, NEARBY_RADIUS_KM) } ?: LocationStatus.Unavailable
                LocationAccess.PERMISSION_DENIED -> LocationStatus.PermissionDenied
                LocationAccess.SERVICES_OFF -> LocationStatus.ServicesOff
            }

            val failed = try {
                val stored = repository.refresh(near)
                // Room tells observers about the write a moment after it commits. Without this
                // wait, a first launch would flash "no offers" between the spinner stopping and
                // the list arriving.
                if (stored > 0) withTimeoutOrNull(PUBLISH_TIMEOUT_MS) { offers.first { it.isNotEmpty() } }
                false
            } catch (_: IOException) {
                true
            } catch (_: HttpException) {
                true
            } catch (_: SerializationException) {
                true
            }
            // A superseded (cancelled) refresh must not overwrite the state of the one that replaced it.
            if (refreshJob === coroutineContext[Job]) {
                refreshFailed.value = failed
                isRefreshing.value = false
            }
        }
        refreshJob = job
        job.start()
    }

    private companion object {
        const val KEY_SORT_ORDER = "sort_order"
        const val KEY_CATEGORY = "category"
        const val PUBLISH_TIMEOUT_MS = 1_000L
    }
}
