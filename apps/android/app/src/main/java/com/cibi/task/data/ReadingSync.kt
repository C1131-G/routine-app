package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

class ReadingSync(
    private val books: BookDao,
    private val entries: ReadingEntryDao,
    private val weeklyReviews: WeeklyReviewDao,
    private val supabase: SupabaseClient,
) {
    private val mutex = Mutex()

    suspend fun sync(ownerId: String) =
        mutex.withLock {
            val remoteBooks =
                supabase
                    .from("books")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteBook>()
                    .associateBy { it.id }
            books.pending(ownerId).forEach { local ->
                if (changed(remoteBooks[local.id]?.updatedAt, local.lastSyncedAt)) {
                    books.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("books").upsert(local.toRemote())
                    books.markSynced(local.id, local.updatedAt)
                }
            }
            val localBooks = books.all(ownerId).associateBy { it.id }
            supabase
                .from("books")
                .select {
                    filter { eq("user_id", ownerId) }
                }.decodeList<RemoteBook>()
                .forEach { remote ->
                    val local = localBooks[remote.id]
                    if (local == null || !local.pending) books.upsert(remote.toLocal())
                }

            val remoteEntries =
                supabase
                    .from("reading_entries")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteReadingEntry>()
                    .associateBy { it.id }
            entries.pending(ownerId).forEach { local ->
                if (changed(remoteEntries[local.id]?.updatedAt, local.lastSyncedAt)) {
                    entries.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("reading_entries").upsert(local.toRemote())
                    entries.markSynced(local.id, local.updatedAt)
                }
            }
            val localEntries = entries.all(ownerId).associateBy { it.id }
            supabase
                .from("reading_entries")
                .select {
                    filter { eq("user_id", ownerId) }
                }.decodeList<RemoteReadingEntry>()
                .forEach { remote ->
                    val local = localEntries[remote.id]
                    if (local == null || !local.pending) entries.upsert(remote.toLocal())
                }

            val remoteReviews =
                supabase
                    .from("weekly_reviews")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteWeeklyReview>()
                    .associateBy { it.id }
            weeklyReviews.pending(ownerId).forEach { local ->
                if (changed(remoteReviews[local.id]?.updatedAt, local.lastSyncedAt)) {
                    weeklyReviews.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("weekly_reviews").upsert(local.toRemote())
                    weeklyReviews.markSynced(local.id, local.updatedAt)
                }
            }
            val localReviews = weeklyReviews.all(ownerId).associateBy { it.id }
            supabase
                .from("weekly_reviews")
                .select {
                    filter { eq("user_id", ownerId) }
                }.decodeList<RemoteWeeklyReview>()
                .forEach { remote ->
                    val local = localReviews[remote.id]
                    if (local == null || !local.pending) weeklyReviews.upsert(remote.toLocal())
                }
        }

    suspend fun resolveBookConflict(
        book: BookEntity,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("books")
                .select {
                    filter { eq("id", book.id) }
                }.decodeList<RemoteBook>()
                .firstOrNull()
        if (keepLocal) {
            books.upsert(
                book.copy(updatedAt = Instant.now().toString(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false),
            )
        } else if (remote != null) {
            books.upsert(remote.toLocal())
        }
    }

    suspend fun resolveEntryConflict(
        entry: ReadingEntry,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("reading_entries")
                .select {
                    filter { eq("id", entry.id) }
                }.decodeList<RemoteReadingEntry>()
                .firstOrNull()
        if (keepLocal) {
            entries.upsert(
                entry.copy(updatedAt = Instant.now().toString(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false),
            )
        } else if (remote != null) {
            entries.upsert(remote.toLocal())
        }
    }

    suspend fun resolveWeeklyConflict(
        review: WeeklyReview,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("weekly_reviews")
                .select {
                    filter { eq("id", review.id) }
                }.decodeList<RemoteWeeklyReview>()
                .firstOrNull()
        if (keepLocal) {
            weeklyReviews.upsert(
                review.copy(updatedAt = Instant.now().toString(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false),
            )
        } else if (remote != null) {
            weeklyReviews.upsert(remote.toLocal())
        }
    }

    private fun changed(
        remoteUpdatedAt: String?,
        lastSyncedAt: String?,
    ): Boolean = remoteUpdatedAt != null && lastSyncedAt != null && Instant.parse(remoteUpdatedAt) != Instant.parse(lastSyncedAt)
}
