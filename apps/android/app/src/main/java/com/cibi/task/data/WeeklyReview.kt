package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "weekly_reviews")
data class WeeklyReview(
    @PrimaryKey val id: String,
    val ownerId: String,
    val weekStart: String,
    val worked: String,
    val adjust: String,
    val updatedAt: String,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteWeeklyReview(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    @SerialName("week_start") val weekStart: String,
    val worked: String,
    val adjust: String,
    @SerialName("updated_at") val updatedAt: String,
)

fun WeeklyReview.toRemote() = RemoteWeeklyReview(id, ownerId, weekStart, worked, adjust, updatedAt)

fun RemoteWeeklyReview.toLocal() = WeeklyReview(id, ownerId, weekStart, worked, adjust, updatedAt, lastSyncedAt = updatedAt)
