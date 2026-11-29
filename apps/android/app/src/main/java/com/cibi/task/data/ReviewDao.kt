package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReviewDao {
    @Query("SELECT * FROM daily_reviews WHERE ownerId = :ownerId")
    fun observe(ownerId: String): Flow<List<DailyReview>>

    @Query("SELECT * FROM daily_reviews WHERE ownerId = :ownerId AND reviewDate = :day LIMIT 1")
    suspend fun byDay(
        ownerId: String,
        day: String,
    ): DailyReview?

    @Query("SELECT * FROM daily_reviews WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<DailyReview>

    @Query("SELECT * FROM daily_reviews WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<DailyReview>

    @Query("SELECT COUNT(*) FROM daily_reviews WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: DailyReview)

    @Query("UPDATE daily_reviews SET pending = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM daily_reviews")
    suspend fun clear()
}
