package com.check.coupon.data.local

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Version history:
 * 1. Offers (id, name, image, cash back, server position).
 * 2. Nearest store columns for location searches. Purely additive, so Room migrates it automatically.
 * 3. Offer category and the nearest store's coordinates (for directions). Also additive.
 */
@Database(
    entities = [OfferEntity::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class CouponDatabase : RoomDatabase() {
    abstract fun offerDao(): OfferDao

    companion object {
        const val NAME = "coupon.db"
    }
}
