package com.check.coupon.ui.offers

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.check.coupon.data.repository.NEARBY_RADIUS_KM
import com.check.coupon.model.GeoPoint
import com.check.coupon.model.OfferCategory
import com.check.coupon.model.SortOrder
import com.check.coupon.testing.FakeLocationProvider
import com.check.coupon.testing.FakeOfferRepository
import com.check.coupon.testing.MainDispatcherRule
import com.check.coupon.testing.dawn
import com.check.coupon.testing.dove
import com.check.coupon.testing.sampleOffers
import com.check.coupon.testing.tide
import com.check.coupon.testing.torontoCityHall
import com.check.coupon.testing.torontoOffers
import com.check.coupon.testing.triscuit
import com.check.coupon.ui.location.LocationAccess
import com.check.coupon.ui.location.LocationStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfferListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeOfferRepository()
    private val locationProvider = FakeLocationProvider()

    private fun viewModel(savedState: SavedStateHandle = SavedStateHandle()) =
        OfferListViewModel(repository, locationProvider, savedState)

    // --- Location -------------------------------------------------------------------------------

    @Test
    fun `nothing is fetched until the UI reports location access`() = runTest {
        viewModel().uiState.test {
            val state = expectMostRecentItem()
            assertEquals(LocationStatus.Unknown, state.locationStatus)
            assertFalse(state.isRefreshing)
        }
        assertEquals(0, repository.refreshCount)
    }

    @Test
    fun `with access granted, offers near the device are fetched`() = runTest {
        locationProvider.location = torontoCityHall
        repository.nextRefresh = { near -> if (near == torontoCityHall) torontoOffers else sampleOffers }
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(LocationStatus.Nearby(torontoCityHall, NEARBY_RADIUS_KM), state.locationStatus)
            assertEquals(torontoOffers, state.offers)
            assertFalse(state.isRefreshing)
        }
        assertEquals<List<GeoPoint?>>(listOf(torontoCityHall), repository.refreshLocations)
    }

    @Test
    fun `status is Locating while waiting for the location fix`() = runTest {
        locationProvider.location = torontoCityHall
        val fix = CompletableDeferred<Unit>()
        locationProvider.fixGate = fix
        val viewModel = viewModel()

        viewModel.uiState.test {
            expectMostRecentItem()
            viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

            val waiting = expectMostRecentItem()
            assertEquals(LocationStatus.Locating, waiting.locationStatus)
            assertTrue(waiting.isRefreshing)
            assertEquals(0, repository.refreshCount, "the offer request waits for the fix")

            fix.complete(Unit)
            val done = expectMostRecentItem()
            assertTrue(done.locationStatus is LocationStatus.Nearby)
            assertFalse(done.isRefreshing)
        }
    }

    @Test
    fun `without permission every offer is fetched`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(LocationStatus.PermissionDenied, state.locationStatus)
            assertEquals(sampleOffers, state.offers)
        }
        assertEquals<List<GeoPoint?>>(listOf(null), repository.refreshLocations)
        assertEquals(0, locationProvider.requests, "never ask for a location without permission")
    }

    @Test
    fun `with location switched off every offer is fetched`() = runTest {
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.SERVICES_OFF)

        viewModel.uiState.test {
            assertEquals(LocationStatus.ServicesOff, expectMostRecentItem().locationStatus)
        }
        assertEquals<List<GeoPoint?>>(listOf(null), repository.refreshLocations)
        assertEquals(0, locationProvider.requests)
    }

    @Test
    fun `no location fix falls back to every offer`() = runTest {
        locationProvider.location = null
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.uiState.test {
            assertEquals(LocationStatus.Unavailable, expectMostRecentItem().locationStatus)
        }
        assertEquals<List<GeoPoint?>>(listOf(null), repository.refreshLocations)
    }

    @Test
    fun `reporting the same access again does not refetch`() = runTest {
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        assertEquals(1, repository.refreshCount)
    }

    @Test
    fun `turning location on later switches to nearby offers`() = runTest {
        locationProvider.location = torontoCityHall
        repository.nextRefresh = { near -> if (near == null) sampleOffers else torontoOffers }
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.SERVICES_OFF)
        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(torontoOffers, state.offers)
            assertTrue(state.locationStatus is LocationStatus.Nearby)
        }
        assertEquals<List<GeoPoint?>>(listOf(null, torontoCityHall), repository.refreshLocations)
    }

    @Test
    fun `access change supersedes an in-flight refresh`() = runTest {
        locationProvider.location = torontoCityHall
        repository.refreshGate = CompletableDeferred() // The first request never finishes.
        repository.nextRefresh = { near -> if (near == null) sampleOffers else torontoOffers }
        val viewModel = viewModel()

        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)
        repository.refreshGate = null
        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertFalse(state.isRefreshing)
            assertEquals(torontoOffers, state.offers)
        }
    }

    @Test
    fun `manual refresh fetches a fresh location`() = runTest {
        locationProvider.location = torontoCityHall
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.refresh()

        assertEquals(2, locationProvider.requests)
        assertEquals<List<GeoPoint?>>(listOf(torontoCityHall, torontoCityHall), repository.refreshLocations)
    }

    // --- Sorting, errors, refresh state ---------------------------------------------------------

    @Test
    fun `refresh keeps going until the stored offers reach the list`() = runTest {
        repository.publishLate = true
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()

        viewModel.uiState.test {
            expectMostRecentItem()
            viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

            // Written, but the list hasn't caught up: still refreshing, so no "no offers" flash.
            val written = expectMostRecentItem()
            assertTrue(written.isRefreshing)
            assertTrue(written.offers.isEmpty())

            repository.publishPending()
            val published = expectMostRecentItem()
            assertFalse(published.isRefreshing)
            assertEquals(sampleOffers.size, published.offers.size)
        }
    }

    @Test
    fun `refresh stops waiting for the list after a second`() = runTest {
        repository.publishLate = true
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()

        viewModel.uiState.test {
            expectMostRecentItem()
            viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)
            assertTrue(expectMostRecentItem().isRefreshing)

            testScheduler.advanceTimeBy(1_001)
            assertFalse(expectMostRecentItem().isRefreshing)
        }
    }

    @Test
    fun `sort orders are applied to the list`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            expectMostRecentItem()

            viewModel.setSortOrder(SortOrder.NAME)
            assertEquals(listOf(triscuit, dawn, dove, tide), awaitItem().offers)

            viewModel.setSortOrder(SortOrder.CASH_BACK_ASCENDING)
            assertEquals(listOf(dawn, triscuit, tide, dove), awaitItem().offers)

            viewModel.setSortOrder(SortOrder.CASH_BACK_DESCENDING)
            assertEquals(listOf(dove, triscuit, tide, dawn), awaitItem().offers)

            viewModel.setSortOrder(SortOrder.FEATURED)
            assertEquals(sampleOffers, awaitItem().offers)
        }
    }

    @Test
    fun `nearest sort orders by store distance`() = runTest {
        locationProvider.location = torontoCityHall
        repository.nextRefresh = { torontoOffers.reversed() }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.setSortOrder(SortOrder.NEAREST)

        viewModel.uiState.test {
            assertEquals(listOf(1.55, 1.55, 2.13), expectMostRecentItem().offers.map { it.store?.distanceKm })
        }
    }

    @Test
    fun `sort order survives process death via SavedStateHandle`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel(SavedStateHandle(mapOf("sort_order" to SortOrder.CASH_BACK_DESCENDING)))
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(SortOrder.CASH_BACK_DESCENDING, state.sortOrder)
            assertEquals(dove, state.offers.first())
        }
    }

    @Test
    fun `failed refresh keeps cached offers and flags the error until shown`() = runTest {
        val cached = FakeOfferRepository(initial = sampleOffers).apply { nextRefresh = { throw IOException("offline") } }
        val viewModel = OfferListViewModel(cached, locationProvider, SavedStateHandle())
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertEquals(sampleOffers, state.offers)
            assertTrue(state.refreshFailed)

            viewModel.refreshErrorShown()
            assertFalse(awaitItem().refreshFailed)
        }
    }

    @Test
    fun `duplicate refreshes are ignored while one is in flight`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.refreshGate = gate
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            assertTrue(expectMostRecentItem().isRefreshing)
            viewModel.refresh()
            assertEquals(1, repository.refreshCount)

            gate.complete(Unit)
            val state = expectMostRecentItem()
            assertFalse(state.isRefreshing)
            assertEquals(sampleOffers, state.offers)
        }
    }

    @Test
    fun `failed restart after cancellation reports the failure`() = runTest {
        repository.refreshGate = CompletableDeferred()
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        repository.refreshGate = null
        repository.nextRefresh = { throw IOException("offline") }
        viewModel.restartRefresh()

        viewModel.uiState.test {
            val state = expectMostRecentItem()
            assertFalse(state.isRefreshing)
            assertTrue(state.refreshFailed)
        }
    }

    // --- Categories and summary -----------------------------------------------------------------

    @Test
    fun `categories are counted largest first and a filter narrows the list`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            val all = expectMostRecentItem()
            assertEquals(
                listOf(
                    CategoryCount(OfferCategory.HOUSEHOLD, 2),
                    CategoryCount(OfferCategory.SNACKS, 1),
                    CategoryCount(OfferCategory.PERSONAL_CARE, 1),
                ),
                all.categories,
            )
            assertEquals(null, all.selectedCategory)

            viewModel.setCategory(OfferCategory.HOUSEHOLD)
            val household = awaitItem()
            assertEquals(OfferCategory.HOUSEHOLD, household.selectedCategory)
            assertEquals(listOf(tide, dawn), household.offers)
            assertEquals(4, household.summary.offerCount, "the summary covers the whole list, not the filter")

            viewModel.setCategory(null)
            assertEquals(sampleOffers, awaitItem().offers)
        }
    }

    @Test
    fun `filter and sort combine`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.setCategory(OfferCategory.HOUSEHOLD)
        viewModel.setSortOrder(SortOrder.CASH_BACK_ASCENDING)

        viewModel.uiState.test {
            assertEquals(listOf(dawn, tide), expectMostRecentItem().offers)
        }
    }

    @Test
    fun `a category with no offers in the list falls back to every offer`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel(SavedStateHandle(mapOf("category" to OfferCategory.HOUSEHOLD.id)))
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            assertEquals(listOf(tide, dawn), expectMostRecentItem().offers, "restored from SavedStateHandle")

            // Say the list came from another city that has no pantry offers.
            viewModel.setCategory(OfferCategory.PANTRY)
            val fallback = expectMostRecentItem()
            assertEquals(null, fallback.selectedCategory)
            assertEquals(sampleOffers, fallback.offers)
        }
    }

    @Test
    fun `summary totals cash back and counts distinct nearby stores`() = runTest {
        locationProvider.location = torontoCityHall
        repository.nextRefresh = { torontoOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.GRANTED)

        viewModel.uiState.test {
            assertEquals(
                OfferSummary(offerCount = 3, totalCashBack = 4.5, storeCount = 2, city = "Toronto"),
                expectMostRecentItem().summary,
            )
        }
    }

    @Test
    fun `summary without a location search has no stores`() = runTest {
        repository.nextRefresh = { sampleOffers }
        val viewModel = viewModel()
        viewModel.onLocationAccessChanged(LocationAccess.PERMISSION_DENIED)

        viewModel.uiState.test {
            assertEquals(OfferSummary(offerCount = 4, totalCashBack = 5.0, storeCount = 0, city = null), expectMostRecentItem().summary)
        }
    }
}
