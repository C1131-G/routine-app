package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class WeeklyReviewRepository(
    private val weeklyReviews: WeeklyReviewDao,
    supabase: SupabaseClient,
    private val scheduleSync: () -> Unit,
) {
    private val syncEngine = WeeklyReviewSync(weeklyReviews, supabase)

    suspend fun hasReview(
        ownerId: String,
        weekStart: String,
    ): Boolean = weeklyReviews.byWeek(ownerId, weekStart) != null

    fun observeWeeklyReviews(ownerId: String) = weeklyReviews.observe(ownerId)

    suspend fun saveWeeklyReview(
        ownerId: String,
        weekStart: String,
        worked: String,
        adjust: String,
    ) {
        val date = LocalDate.parse(weekStart)
        if (date.dayOfWeek != DayOfWeek.MONDAY || (worked.isBlank() && adjust.isBlank())) return
        val existing = weeklyReviews.byWeek(ownerId, weekStart)
        weeklyReviews.upsert(
            WeeklyReview(
                id = existing?.id ?: UUID.nameUUIDFromBytes("weekly:$ownerId:$weekStart".toByteArray()).toString(),
                ownerId = ownerId,
                weekStart = weekStart,
                worked = worked.trim().take(2000),
                adjust = adjust.trim().take(2000),
                updatedAt = Instant.now().toString(),
                pending = true,
                lastSyncedAt = existing?.lastSyncedAt,
            ),
        )
        scheduleSync()
    }

    suspend fun pendingCount(ownerId: String) = weeklyReviews.pendingCount(ownerId)

    suspend fun clear() = weeklyReviews.clear()

    suspend fun sync(ownerId: String) = syncEngine.sync(ownerId)

    suspend fun resolveWeeklyConflict(
        review: WeeklyReview,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveWeeklyConflict(review, keepLocal)
        scheduleSync()
    }
}
