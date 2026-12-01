package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE ownerId = :ownerId ORDER BY archivedAt IS NOT NULL, updatedAt DESC")
    fun observe(ownerId: String): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<HabitEntity>

    @Query("SELECT COUNT(*) FROM habits WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity)

    @Query("UPDATE habits SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE habits SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM habits")
    suspend fun clear()
}

@Dao
interface HabitCheckinDao {
    @Query("SELECT * FROM habit_checkins WHERE ownerId = :ownerId ORDER BY checkinDate DESC")
    fun observe(ownerId: String): Flow<List<HabitCheckin>>

    @Query("SELECT * FROM habit_checkins WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<HabitCheckin>

    @Query("SELECT * FROM habit_checkins WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<HabitCheckin>

    @Query("SELECT COUNT(*) FROM habit_checkins WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(checkin: HabitCheckin)

    @Query("UPDATE habit_checkins SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE habit_checkins SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM habit_checkins WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM habit_checkins WHERE habitId = :habitId")
    suspend fun deleteForHabit(habitId: String)

    @Query("DELETE FROM habit_checkins")
    suspend fun clear()
}
