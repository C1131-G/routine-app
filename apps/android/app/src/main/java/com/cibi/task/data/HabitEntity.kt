package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val kind: String,
    val cue: String,
    val daysMask: Int,
    val startDate: String,
    val archivedAt: String? = null,
    val updatedAt: String,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteHabit(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    val title: String,
    val kind: String,
    val cue: String,
    @SerialName("days_mask") val daysMask: Int,
    @SerialName("start_date") val startDate: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("archived_at") val archivedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String,
)

fun HabitEntity.toRemote() = RemoteHabit(id, ownerId, title, kind, cue, daysMask, startDate, archivedAt, updatedAt)

fun RemoteHabit.toLocal() = HabitEntity(id, ownerId, title, kind, cue, daysMask, startDate, archivedAt, updatedAt, lastSyncedAt = updatedAt)
