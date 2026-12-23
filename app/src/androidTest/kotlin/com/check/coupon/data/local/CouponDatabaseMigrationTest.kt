package com.check.coupon.data.local

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class CouponDatabaseMigrationTest {

    private val dbName = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), CouponDatabase::class.java)

    @Test
    fun migrate1To2KeepsCachedOffersAndAddsEmptyStoreColumns() = runTest {
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                "INSERT INTO offers (offer_id, name, image_url, cash_back, position) VALUES ('40408', 'Triscuit', 'http://img', 1.0, 0)",
            )
        }

        // Validates the migrated schema against the exported schemas/2.json.
        helper.runMigrationsAndValidate(dbName, 2, true).close()

        val database = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), CouponDatabase::class.java, dbName).build()
        try {
            val offer = database.offerDao().observeById("40408").first()!!
            assertEquals("Triscuit", offer.name)
            assertNull(offer.storeName)
            assertNull(offer.distanceKm)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrate2To3KeepsCachedOffersAndAddsCategoryAndStoreCoordinates() = runTest {
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                "INSERT INTO offers (offer_id, name, image_url, cash_back, position, store_name, store_city, distance_km) " +
                    "VALUES ('40408', 'Triscuit', 'http://img', 1.0, 0, 'Queen West Market', 'Toronto', 1.55)",
            )
        }

        // Validates the migrated schema against the exported schemas/3.json.
        helper.runMigrationsAndValidate(dbName, 3, true).close()

        val database = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), CouponDatabase::class.java, dbName).build()
        try {
            val offer = database.offerDao().observeById("40408").first()!!
            assertEquals("Queen West Market", offer.storeName)
            assertEquals(1.55, offer.distanceKm)
            assertNull(offer.category, "shown as Other until the next refresh")
            assertNull(offer.storeLatitude)
            assertNull(offer.storeLongitude)
        } finally {
            database.close()
        }
    }
}
