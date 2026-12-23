package com.check.coupon.di

import com.check.coupon.data.repository.DefaultOfferRepository
import com.check.coupon.data.repository.OfferRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {

    @Binds
    fun bindOfferRepository(impl: DefaultOfferRepository): OfferRepository
}
