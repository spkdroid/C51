package com.check.coupon.di

import android.content.Context
import androidx.room.Room
import com.check.coupon.data.local.CouponDatabase
import com.check.coupon.data.local.OfferDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CouponDatabase =
        Room.databaseBuilder(context, CouponDatabase::class.java, CouponDatabase.NAME).build()

    @Provides
    fun provideOfferDao(database: CouponDatabase): OfferDao = database.offerDao()
}
