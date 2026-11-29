package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val title: String,
    val author: String,
    val totalPages: Int?,
    val status: String,
    val updatedAt: String,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteBook(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    val title: String,
    val author: String,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS) @SerialName("total_pages") val totalPages: Int? = null,
    val status: String,
    @SerialName("updated_at") val updatedAt: String,
)

fun BookEntity.toRemote() = RemoteBook(id, ownerId, title, author, totalPages, status, updatedAt)

fun RemoteBook.toLocal() = BookEntity(id, ownerId, title, author, totalPages, status, updatedAt, lastSyncedAt = updatedAt)
