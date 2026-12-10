package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
                if (!cloudWins(remoteReviews[local.id]?.updatedAt, local.updatedAt, local.lastSyncedAt)) {
                    supabase.from("weekly_reviews").upsert(local.toRemote())
                }
                weeklyReviews.markSynced(local.id, local.updatedAt)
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
}
