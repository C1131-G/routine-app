package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

class WeeklyReviewSync(
    private val weeklyReviews: WeeklyReviewDao,
    private val supabase: SupabaseClient,
) {
    private val mutex = Mutex()

    suspend fun sync(ownerId: String) =
        mutex.withLock {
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
