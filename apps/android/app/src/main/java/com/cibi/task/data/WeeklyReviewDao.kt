package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeeklyReviewDao {
    @Query("SELECT * FROM weekly_reviews WHERE ownerId = :ownerId ORDER BY weekStart DESC")
    fun observe(ownerId: String): Flow<List<WeeklyReview>>

    @Query("SELECT * FROM weekly_reviews WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<WeeklyReview>

    @Query("SELECT * FROM weekly_reviews WHERE ownerId = :ownerId AND weekStart = :weekStart LIMIT 1")
    suspend fun byWeek(
        ownerId: String,
        weekStart: String,
    ): WeeklyReview?

    @Query("SELECT * FROM weekly_reviews WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<WeeklyReview>

    @Query("SELECT COUNT(*) FROM weekly_reviews WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: WeeklyReview)

    @Query("UPDATE weekly_reviews SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE weekly_reviews SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM weekly_reviews")
    suspend fun clear()
}
