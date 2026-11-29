package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "habit_checkins")
data class HabitCheckin(
    @PrimaryKey val id: String,
    val ownerId: String,
    val habitId: String,
    val checkinDate: String,
    val succeeded: Boolean,
    val note: String,
    val updatedAt: String,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteHabitCheckin(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    @SerialName("habit_id") val habitId: String,
    @SerialName("checkin_date") val checkinDate: String,
    val succeeded: Boolean,
    val note: String,
    @SerialName("updated_at") val updatedAt: String,
)

fun HabitCheckin.toRemote() = RemoteHabitCheckin(id, ownerId, habitId, checkinDate, succeeded, note, updatedAt)

fun RemoteHabitCheckin.toLocal() = HabitCheckin(id, ownerId, habitId, checkinDate, succeeded, note, updatedAt, lastSyncedAt = updatedAt)
