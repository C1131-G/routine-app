package com.cibi.task.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RoutineExportTest {
    @Test
    fun exportIncludesPendingDataAndClearRemovesEveryTable() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val owner = UUID.randomUUID().toString()
            val other = UUID.randomUUID().toString()
            val database = Room.inMemoryDatabaseBuilder(context, RoutineDatabase::class.java).build()
            try {
                database.tasks().upsert(TaskEntity("task", owner, "Plan", false, "2026-11-29T00:00:00Z", pending = true))
                database.tasks().upsert(TaskEntity("other-task", other, "Private", false, "2026-11-29T00:00:00Z"))
                database.reviews().upsert(DailyReview("review", owner, "2026-11-29", "Reflected", "2026-11-29T00:00:00Z"))
                database.habits().upsert(
                    HabitEntity("habit", owner, "Walk", "build", "Morning", 127, "2026-11-29", updatedAt = "2026-11-29T00:00:00Z"),
                )
                database.habitCheckins().upsert(HabitCheckin("checkin", owner, "habit", "2026-11-29", true, "Done", "2026-11-29T00:00:00Z"))
                database.books().upsert(BookEntity("book", owner, "Book", "Author", 100, "reading", "2026-11-29T00:00:00Z"))
                database.readingEntries().upsert(ReadingEntry("entry", owner, "book", "2026-11-29", 10, "Learned", "2026-11-29T00:00:00Z"))
                database.weeklyReviews().upsert(WeeklyReview("week", owner, "2026-11-23", "Good", "Earlier", "2026-11-29T00:00:00Z"))

                val export = Json.decodeFromString<RoutineExport>(database.exportJson(owner))
                assertEquals(1, export.formatVersion)
                assertEquals("Plan", export.tasks.single().title)
                assertTrue(export.tasks.single().pending)
                assertEquals("Reflected", export.dailyReviews.single().note)
                assertEquals("Walk", export.habits.single().title)
                assertEquals("Done", export.habitCheckins.single().note)
                assertEquals("Book", export.books.single().title)
                assertEquals("Learned", export.readingEntries.single().learned)
                assertEquals("Good", export.weeklyReviews.single().worked)

                database.clearAllData()
                assertTrue(database.tasks().all(owner).isEmpty())
                assertTrue(database.tasks().all(other).isEmpty())
                assertTrue(database.reviews().all(owner).isEmpty())
                assertTrue(database.habits().all(owner).isEmpty())
                assertTrue(database.habitCheckins().all(owner).isEmpty())
                assertTrue(database.books().all(owner).isEmpty())
                assertTrue(database.readingEntries().all(owner).isEmpty())
                assertTrue(database.weeklyReviews().all(owner).isEmpty())
            } finally {
                database.close()
            }
        }
}
