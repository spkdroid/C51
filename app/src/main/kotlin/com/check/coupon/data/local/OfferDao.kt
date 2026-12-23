package com.check.coupon.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface OfferDao {

    @Query("SELECT * FROM offers ORDER BY position")
    fun observeAll(): Flow<List<OfferEntity>>

    @Query("SELECT * FROM offers WHERE offer_id = :offerId")
    fun observeById(offerId: String): Flow<OfferEntity?>

    @Upsert
    suspend fun upsertAll(offers: List<OfferEntity>)

    @Query("DELETE FROM offers")
    suspend fun deleteAll()

    /** Atomically swaps the cached batch for a fresh one, so observers never see a half-written list. */
    @Transaction
    suspend fun replaceAll(offers: List<OfferEntity>) {
        deleteAll()
        upsertAll(offers)
    }
}
