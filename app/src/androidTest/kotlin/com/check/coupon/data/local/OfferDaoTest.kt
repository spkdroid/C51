package com.check.coupon.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNull

@RunWith(AndroidJUnit4::class)
class OfferDaoTest {

    private lateinit var database: CouponDatabase
    private lateinit var dao: OfferDao

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), CouponDatabase::class.java).build()
        dao = database.offerDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun observeAllReturnsOffersByPosition() = runTest {
        dao.replaceAll(listOf(entity("b", position = 1), entity("a", position = 0), entity("c", position = 2)))

        assertEquals(listOf("a", "b", "c"), dao.observeAll().first().map { it.offerId })
    }

    @Test
    fun replaceAllRemovesOffersMissingFromTheNewBatch() = runTest {
        dao.replaceAll(listOf(entity("old", 0), entity("kept", 1)))

        dao.replaceAll(listOf(entity("kept", 0), entity("new", 1)))

        assertEquals(listOf("kept", "new"), dao.observeAll().first().map { it.offerId })
        assertNull(dao.observeById("old").first())
    }

    @Test
    fun observeByIdReturnsTheOffer() = runTest {
        dao.replaceAll(listOf(entity("40408", 0)))

        assertEquals("Offer 40408", dao.observeById("40408").first()?.name)
    }

    private fun entity(id: String, position: Int) =
        OfferEntity(offerId = id, name = "Offer $id", imageUrl = null, cashBack = 1.0, position = position)
}
