package com.check.coupon.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.check.coupon.data.repository.OfferRepository
import com.check.coupon.model.Offer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface OfferDetailUiState {
    data object Loading : OfferDetailUiState
    data object NotFound : OfferDetailUiState
    data class Success(val offer: Offer) : OfferDetailUiState
}

@HiltViewModel(assistedFactory = OfferDetailViewModel.Factory::class)
class OfferDetailViewModel @AssistedInject constructor(
    @Assisted offerId: String,
    repository: OfferRepository,
) : ViewModel() {

    val uiState: StateFlow<OfferDetailUiState> = repository.observeOffer(offerId)
        .map { offer -> if (offer == null) OfferDetailUiState.NotFound else OfferDetailUiState.Success(offer) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = OfferDetailUiState.Loading,
        )

    @AssistedFactory
    interface Factory {
        fun create(offerId: String): OfferDetailViewModel
    }
}
