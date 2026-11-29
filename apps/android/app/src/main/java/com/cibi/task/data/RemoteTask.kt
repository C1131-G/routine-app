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
    @SerialName("planned_date") val plannedDate: String? = null,
    @SerialName("due_time") val dueTime: String? = null,
    val frequency: String = "once",
    @SerialName("series_id") val seriesId: String? = null,
    @SerialName("incomplete_reason") val incompleteReason: String? = null,
    @SerialName("review_note") val reviewNote: String? = null,
)

fun TaskEntity.toRemote() =
    RemoteTask(id, ownerId, title, isDone, updatedAt, deletedAt, plannedDate, dueTime, frequency, seriesId, incompleteReason, reviewNote)

fun RemoteTask.toLocal() =
    TaskEntity(
        id = id,
        ownerId = ownerId,
        title = title,
        isDone = isDone,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        lastSyncedAt = updatedAt,
        plannedDate = plannedDate,
        dueTime = dueTime,
        frequency = frequency,
        seriesId = seriesId,
        incompleteReason = incompleteReason,
        reviewNote = reviewNote,
    )
