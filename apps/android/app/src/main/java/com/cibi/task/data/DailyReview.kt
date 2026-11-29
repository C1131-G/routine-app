package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "daily_reviews")
data class DailyReview(
    @PrimaryKey val id: String,
    val ownerId: String,
    val reviewDate: String,
    val note: String,
    val updatedAt: String,
    val pending: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteReview(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    @SerialName("review_date") val reviewDate: String,
    val note: String,
    @SerialName("updated_at") val updatedAt: String,
)

fun DailyReview.toRemote() = RemoteReview(id, ownerId, reviewDate, note, updatedAt)

fun RemoteReview.toLocal() = DailyReview(id, ownerId, reviewDate, note, updatedAt, lastSyncedAt = updatedAt)
