package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class ReadingRepository(
    private val books: BookDao,
    private val entries: ReadingEntryDao,
    private val weeklyReviews: WeeklyReviewDao,
    supabase: SupabaseClient,
    private val scheduleSync: () -> Unit,
) {
    private val syncEngine = ReadingSync(books, entries, weeklyReviews, supabase)

    fun observeBooks(ownerId: String) = books.observe(ownerId)

    fun observeEntries(ownerId: String) = entries.observe(ownerId)

    fun observeWeeklyReviews(ownerId: String) = weeklyReviews.observe(ownerId)

    suspend fun addBook(
        ownerId: String,
        title: String,
        author: String,
        totalPages: Int?,
    ) {
        val cleanTitle = title.trim().take(200)
        if (cleanTitle.isEmpty() || (totalPages != null && totalPages <= 0)) return
        books.upsert(
            BookEntity(
                id = UUID.randomUUID().toString(),
                ownerId = ownerId,
                title = cleanTitle,
                author = author.trim().take(160),
                totalPages = totalPages,
                status = "reading",
                updatedAt = Instant.now().toString(),
                pending = true,
            ),
        )
        scheduleSync()
    }

    suspend fun editBook(
        book: BookEntity,
        title: String,
        author: String,
        totalPages: Int?,
        status: String,
    ) {
        val cleanTitle = title.trim().take(200)
        if (cleanTitle.isEmpty() || (totalPages != null && totalPages <= 0) || status !in statuses) return
        books.upsert(
            book.copy(
                title = cleanTitle,
                author = author.trim().take(160),
                totalPages = totalPages,
                status = status,
                updatedAt = Instant.now().toString(),
                pending = true,
                conflict = false,
            ),
        )
        scheduleSync()
    }

    suspend fun logReading(
        book: BookEntity,
        day: String,
        pagesRead: Int,
        learned: String,
    ) {
        LocalDate.parse(day)
        if (pagesRead !in 1..10000) return
        val existing = entries.byBookDay(book.ownerId, book.id, day)
        entries.upsert(
            ReadingEntry(
                id = existing?.id ?: UUID.nameUUIDFromBytes("reading:${book.id}:$day".toByteArray()).toString(),
                ownerId = book.ownerId,
                bookId = book.id,
                entryDate = day,
                pagesRead = pagesRead,
                learned = learned.trim().take(2000),
                updatedAt = Instant.now().toString(),
                pending = true,
                lastSyncedAt = existing?.lastSyncedAt,
            ),
        )
        scheduleSync()
    }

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

    suspend fun pendingCount(ownerId: String) =
        books.pendingCount(ownerId) + entries.pendingCount(ownerId) + weeklyReviews.pendingCount(ownerId)

    suspend fun clear() {
        weeklyReviews.clear()
        entries.clear()
        books.clear()
    }

    suspend fun sync(ownerId: String) = syncEngine.sync(ownerId)

    suspend fun resolveBookConflict(
        book: BookEntity,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveBookConflict(book, keepLocal)
        scheduleSync()
    }

    suspend fun resolveEntryConflict(
        entry: ReadingEntry,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveEntryConflict(entry, keepLocal)
        scheduleSync()
    }

    suspend fun resolveWeeklyConflict(
        review: WeeklyReview,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveWeeklyConflict(review, keepLocal)
        scheduleSync()
    }

    private companion object {
        val statuses = setOf("reading", "paused", "finished")
    }
}
