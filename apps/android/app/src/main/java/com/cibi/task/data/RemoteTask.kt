package com.cibi.task.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteTask(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    val title: String,
    @SerialName("is_done") val isDone: Boolean,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

fun TaskEntity.toRemote() = RemoteTask(id, ownerId, title, isDone, updatedAt, deletedAt)

fun RemoteTask.toLocal() =
    TaskEntity(
        id = id,
        ownerId = ownerId,
        title = title,
        isDone = isDone,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        lastSyncedAt = updatedAt,
    )
