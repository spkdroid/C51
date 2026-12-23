package com.check.coupon.ui.detail

import app.cash.turbine.test
import com.check.coupon.testing.FakeOfferRepository
import com.check.coupon.testing.MainDispatcherRule
import com.check.coupon.testing.sampleOffers
import com.check.coupon.testing.tide
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertEquals

class OfferDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `emits the requested offer`() = runTest {
        val viewModel = OfferDetailViewModel(tide.id, FakeOfferRepository(sampleOffers))

        viewModel.uiState.test {
            assertEquals(OfferDetailUiState.Success(tide), expectMostRecentItem())
        }
    }

    @Test
    fun `emits NotFound for an unknown offer`() = runTest {
        val viewModel = OfferDetailViewModel("missing", FakeOfferRepository(sampleOffers))

        viewModel.uiState.test {
            assertEquals(OfferDetailUiState.NotFound, expectMostRecentItem())
        }
    }
}
