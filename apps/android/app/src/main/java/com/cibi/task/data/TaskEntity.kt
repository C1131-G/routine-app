package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey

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
)
