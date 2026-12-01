package com.cibi.task.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeActive(ownerId: String): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE ownerId = :ownerId AND deletedAt IS NULL AND plannedDate = :day ORDER BY dueTime IS NULL, dueTime, updatedAt",
    )
    fun observeDay(
        ownerId: String,
        day: String,
    ): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pending(ownerId: String): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId")
    suspend fun all(ownerId: String): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE ownerId = :ownerId AND pending = 1")
    suspend fun pendingCount(ownerId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Query("UPDATE tasks SET pending = 0, conflict = 0, lastSyncedAt = :updatedAt WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(
        id: String,
        updatedAt: String,
    )

    @Query("UPDATE tasks SET conflict = 1 WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markConflict(
        id: String,
        updatedAt: String,
    )

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks")
    suspend fun clear()
}
