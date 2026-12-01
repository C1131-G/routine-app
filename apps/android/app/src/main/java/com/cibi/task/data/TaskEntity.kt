package com.cibi.task.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val isDone: Boolean,
    val updatedAt: String,
    val deletedAt: String? = null,
    val lastSyncedAt: String? = null,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val plannedDate: String? = null,
    val dueTime: String? = null,
    @ColumnInfo(defaultValue = "'once'") val frequency: String = "once",
    val seriesId: String? = null,
    val incompleteReason: String? = null,
    val reviewNote: String? = null,
    /** "work" or "personal"; older tasks without one count as personal. */
    val category: String? = null,
    /** JSON list of [TaskStep]; null when the task has no steps. */
    val steps: String? = null,
    /** Position the person dragged the task to; null keeps the default time order. */
    val sortOrder: Int? = null,
)
