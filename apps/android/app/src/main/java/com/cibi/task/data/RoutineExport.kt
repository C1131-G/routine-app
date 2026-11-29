package com.cibi.task.data

import androidx.room.withTransaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

@Serializable
data class RoutineExport(
    val formatVersion: Int = 1,
    val exportedAt: String,
    val tasks: List<TaskEntity>,
    val dailyReviews: List<DailyReview>,
    val habits: List<HabitEntity>,
    val habitCheckins: List<HabitCheckin>,
    val books: List<BookEntity>,
    val readingEntries: List<ReadingEntry>,
    val weeklyReviews: List<WeeklyReview>,
)

suspend fun RoutineDatabase.exportJson(ownerId: String): String =
    withTransaction {
        Json.encodeToString(
            RoutineExport(
                exportedAt = Instant.now().toString(),
                tasks = tasks().all(ownerId),
                dailyReviews = reviews().all(ownerId),
                habits = habits().all(ownerId),
                habitCheckins = habitCheckins().all(ownerId),
                books = books().all(ownerId),
                readingEntries = readingEntries().all(ownerId),
                weeklyReviews = weeklyReviews().all(ownerId),
            ),
        )
    }

suspend fun RoutineDatabase.clearAllData() =
    withTransaction {
        weeklyReviews().clear()
        readingEntries().clear()
        books().clear()
        habitCheckins().clear()
        habits().clear()
        reviews().clear()
        tasks().clear()
    }
