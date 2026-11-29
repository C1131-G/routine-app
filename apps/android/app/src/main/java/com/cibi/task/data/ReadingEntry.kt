package com.cibi.task.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "reading_entries")
data class ReadingEntry(
    @PrimaryKey val id: String,
    val ownerId: String,
    val bookId: String,
    val entryDate: String,
    val pagesRead: Int,
    val learned: String,
    val updatedAt: String,
    val pending: Boolean = false,
    val conflict: Boolean = false,
    val lastSyncedAt: String? = null,
)

@Serializable
data class RemoteReadingEntry(
    val id: String,
    @SerialName("user_id") val ownerId: String,
    @SerialName("book_id") val bookId: String,
    @SerialName("entry_date") val entryDate: String,
    @SerialName("pages_read") val pagesRead: Int,
    val learned: String,
    @SerialName("updated_at") val updatedAt: String,
)

fun ReadingEntry.toRemote() = RemoteReadingEntry(id, ownerId, bookId, entryDate, pagesRead, learned, updatedAt)

fun RemoteReadingEntry.toLocal() = ReadingEntry(id, ownerId, bookId, entryDate, pagesRead, learned, updatedAt, lastSyncedAt = updatedAt)
