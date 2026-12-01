package com.cibi.task.data

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RemoteTask(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    val title: String,
    @SerialName("is_done") val isDone: Boolean,
    @SerialName("updated_at") val updatedAt: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("deleted_at") val deletedAt: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("planned_date") val plannedDate: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("due_time") val dueTime: String? = null,
    val frequency: String = "once",
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("series_id") val seriesId: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("incomplete_reason") val incompleteReason: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("review_note") val reviewNote: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val category: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) val steps: String? = null,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("sort_order") val sortOrder: Int? = null,
)

fun TaskEntity.toRemote() =
    RemoteTask(
        id,
        ownerId,
        title,
        isDone,
        updatedAt,
        deletedAt,
        plannedDate,
        dueTime,
        frequency,
        seriesId,
        incompleteReason,
        reviewNote,
        category,
        steps,
        sortOrder,
    )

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
        category = category,
        steps = steps,
        sortOrder = sortOrder,
    )
