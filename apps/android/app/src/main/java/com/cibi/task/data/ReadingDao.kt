package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books WHERE ownerId = :ownerId ORDER BY status, updatedAt DESC")
    fun observe(ownerId: String): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<BookEntity>

    @Query("SELECT * FROM books WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<BookEntity>

    @Query("SELECT COUNT(*) FROM books WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(book: BookEntity)

    @Query("UPDATE books SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE books SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM books")
    suspend fun clear()
}

@Dao
interface ReadingEntryDao {
    @Query("SELECT * FROM reading_entries WHERE ownerId = :ownerId ORDER BY entryDate DESC")
    fun observe(ownerId: String): Flow<List<ReadingEntry>>

    @Query("SELECT * FROM reading_entries WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<ReadingEntry>

    @Query("SELECT * FROM reading_entries WHERE ownerId = :ownerId AND bookId = :bookId AND entryDate = :day LIMIT 1")
    suspend fun byBookDay(
        ownerId: String,
        bookId: String,
        day: String,
    ): ReadingEntry?

    @Query("SELECT * FROM reading_entries WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<ReadingEntry>

    @Query("SELECT COUNT(*) FROM reading_entries WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ReadingEntry)

    @Query("UPDATE reading_entries SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE reading_entries SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM reading_entries")
    suspend fun clear()
}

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
