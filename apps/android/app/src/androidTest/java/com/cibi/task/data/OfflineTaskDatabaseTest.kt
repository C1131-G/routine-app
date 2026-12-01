package com.cibi.task.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OfflineTaskDatabaseTest {
    @Test
    fun weeklyReflectionCanBeCorrectedOffline() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "weekly-review-test-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val client = createSupabaseClient("https://example.supabase.co", "test") { install(Postgrest) }
            try {
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).build().also { database ->
                    val repository =
                        WeeklyReviewRepository(
                            database.weeklyReviews(),
                            client,
                        ) {}
                    repository.saveWeeklyReview(owner, "2026-11-23", "Worked consistently", "Plan earlier")
                    repository.saveWeeklyReview(owner, "2026-11-23", "Completed four days", "Plan earlier")
                    database.close()
                }
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).build().also { database ->
                    assertTrue(
                        database
                            .weeklyReviews()
                            .all(owner)
                            .single()
                            .pending,
                    )
                    assertEquals(
                        "Completed four days",
                        database
                            .weeklyReviews()
                            .all(owner)
                            .single()
                            .worked,
                    )
                    database.close()
                }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }

    @Test
    fun phaseThreeHabitDataSurvivesUpgrade() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "phase3-migration-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val habitId = UUID.randomUUID().toString()
            try {
                context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).also { old ->
                    old.execSQL(
                        "CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, " +
                            "isDone INTEGER NOT NULL, updatedAt TEXT NOT NULL, deletedAt TEXT, lastSyncedAt TEXT, " +
                            "pending INTEGER NOT NULL, conflict INTEGER NOT NULL, plannedDate TEXT, dueTime TEXT, " +
                            "frequency TEXT NOT NULL DEFAULT 'once', seriesId TEXT, incompleteReason TEXT, reviewNote TEXT)",
                    )
                    old.execSQL(
                        "CREATE TABLE daily_reviews (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                            "reviewDate TEXT NOT NULL, note TEXT NOT NULL, updatedAt TEXT NOT NULL, " +
                            "pending INTEGER NOT NULL, lastSyncedAt TEXT)",
                    )
                    old.execSQL(
                        "CREATE TABLE habits (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, " +
                            "kind TEXT NOT NULL, cue TEXT NOT NULL, daysMask INTEGER NOT NULL, startDate TEXT NOT NULL, " +
                            "archivedAt TEXT, updatedAt TEXT NOT NULL, pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
                    )
                    old.execSQL(
                        "CREATE TABLE habit_checkins (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, habitId TEXT NOT NULL, " +
                            "checkinDate TEXT NOT NULL, succeeded INTEGER NOT NULL, note TEXT NOT NULL, updatedAt TEXT NOT NULL, " +
                            "pending INTEGER NOT NULL, conflict INTEGER NOT NULL, lastSyncedAt TEXT)",
                    )
                    old.execSQL(
                        "INSERT INTO habits VALUES (?, ?, 'Walk', 'build', 'After lunch', 127, '2026-11-29', NULL, " +
                            "'2026-11-29T00:00:00Z', 1, 0, NULL)",
                        arrayOf(habitId, owner),
                    )
                    old.version = 3
                    old.close()
                }
                Room
                    .databaseBuilder(context, RoutineDatabase::class.java, name)
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .build()
                    .also { database ->
                        assertEquals(
                            "Walk",
                            database
                                .habits()
                                .all(owner)
                                .single()
                                .title,
                        )
                        assertTrue(database.weeklyReviews().all(owner).isEmpty())
                        database.close()
                    }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }

    @Test
    fun checkinCanBeCorrectedOffline() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "checkin-test-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val client = createSupabaseClient("https://example.supabase.co", "test") { install(Postgrest) }
            try {
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).build().also { database ->
                    val repository = HabitRepository(database.habits(), database.habitCheckins(), client) {}
                    repository.add(owner, "Avoid sweets", "quit", "After dinner", 127, "2026-11-29")
                    val habit = database.habits().all(owner).single()
                    repository.checkIn(habit, "2026-11-29", true, "Stayed away")
                    repository.checkIn(habit, "2026-11-29", false, "Corrected: had dessert")
                    val entry = database.habitCheckins().all(owner).single()
                    assertEquals(false, entry.succeeded)
                    assertEquals("Corrected: had dessert", entry.note)
                    assertTrue(entry.pending)
                    database.close()
                }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }

    @Test
    fun habitAndCheckinSurviveDatabaseReopen() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "habit-test-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val habit =
                HabitEntity(
                    id = UUID.randomUUID().toString(),
                    ownerId = owner,
                    title = "Read after breakfast",
                    kind = "build",
                    cue = "After breakfast",
                    daysMask = 127,
                    startDate = "2026-11-29",
                    updatedAt = "2026-11-29T00:00:00Z",
                    pending = true,
                )
            val checkin =
                HabitCheckin(
                    id = UUID.randomUUID().toString(),
                    ownerId = owner,
                    habitId = habit.id,
                    checkinDate = "2026-11-29",
                    succeeded = true,
                    note = "Ten minutes",
                    updatedAt = "2026-11-29T20:00:00Z",
                    pending = true,
                )
            try {
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).build().also { database ->
                    database.habits().upsert(habit)
                    database.habitCheckins().upsert(checkin)
                    database.close()
                }
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).build().also { database ->
                    assertEquals(habit, database.habits().all(owner).single())
                    assertEquals(checkin, database.habitCheckins().all(owner).single())
                    assertEquals(2, database.habits().pendingCount(owner) + database.habitCheckins().pendingCount(owner))
                    database.close()
                }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }

    @Test
    fun phaseTwoPlanSurvivesHabitMigration() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "phase2-migration-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val id = UUID.randomUUID().toString()
            try {
                context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).also { old ->
                    old.execSQL(
                        "CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, " +
                            "isDone INTEGER NOT NULL, updatedAt TEXT NOT NULL, deletedAt TEXT, lastSyncedAt TEXT, " +
                            "pending INTEGER NOT NULL, conflict INTEGER NOT NULL, plannedDate TEXT, dueTime TEXT, " +
                            "frequency TEXT NOT NULL DEFAULT 'once', seriesId TEXT, incompleteReason TEXT, reviewNote TEXT)",
                    )
                    old.execSQL(
                        "CREATE TABLE daily_reviews (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, " +
                            "reviewDate TEXT NOT NULL, note TEXT NOT NULL, updatedAt TEXT NOT NULL, " +
                            "pending INTEGER NOT NULL, lastSyncedAt TEXT)",
                    )
                    old.execSQL(
                        "INSERT INTO tasks VALUES (?, ?, 'Morning walk', 1, '2026-11-29T00:00:00Z', " +
                            "NULL, NULL, 0, 0, '2026-11-29', '07:00', 'daily', NULL, NULL, NULL)",
                        arrayOf(id, owner),
                    )
                    old.version = 2
                    old.close()
                }
                Room
                    .databaseBuilder(context, RoutineDatabase::class.java, name)
                    .addMigrations(
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                    ).build()
                    .also { database ->
                        val task = database.tasks().all(owner).single()
                        assertEquals("Morning walk", task.title)
                        assertEquals("daily", task.frequency)
                        assertEquals("2026-11-29", task.plannedDate)
                        assertTrue(database.habits().all(owner).isEmpty())
                        database.close()
                    }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }

    @Test
    fun pendingTaskSurvivesDatabaseReopen() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val databaseName = "offline-test-${UUID.randomUUID()}.db"
            val task =
                TaskEntity(
                    id = UUID.randomUUID().toString(),
                    ownerId = UUID.randomUUID().toString(),
                    title = "Read tonight",
                    isDone = false,
                    updatedAt = "2026-11-29T00:00:00Z",
                    pending = true,
                    plannedDate = "2026-11-29",
                    dueTime = "20:30",
                    frequency = "daily",
                    seriesId = UUID.randomUUID().toString(),
                )

            try {
                Room.databaseBuilder(context, RoutineDatabase::class.java, databaseName).build().also { database ->
                    database.tasks().upsert(task)
                    database.reviews().upsert(
                        DailyReview(
                            UUID.randomUUID().toString(),
                            task.ownerId,
                            "2026-11-29",
                            "Started reading",
                            task.updatedAt,
                            pending = true,
                        ),
                    )
                    database.close()
                }

                Room.databaseBuilder(context, RoutineDatabase::class.java, databaseName).build().also { database ->
                    assertEquals(task, database.tasks().all(task.ownerId).single())
                    assertEquals(1, database.tasks().pendingCount(task.ownerId))
                    assertEquals(
                        "Started reading",
                        database
                            .reviews()
                            .all(task.ownerId)
                            .single()
                            .note,
                    )
                    database.close()
                }
            } finally {
                assertTrue(context.deleteDatabase(databaseName))
            }
        }
    }

    @Test
    fun phaseOneTasksSurviveMigration() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val name = "migration-test-${UUID.randomUUID()}.db"
            val owner = UUID.randomUUID().toString()
            val id = UUID.randomUUID().toString()
            try {
                context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).also { old ->
                    old.execSQL(
                        "CREATE TABLE tasks (id TEXT NOT NULL PRIMARY KEY, ownerId TEXT NOT NULL, title TEXT NOT NULL, " +
                            "isDone INTEGER NOT NULL, updatedAt TEXT NOT NULL, deletedAt TEXT, lastSyncedAt TEXT, " +
                            "pending INTEGER NOT NULL, conflict INTEGER NOT NULL)",
                    )
                    old.execSQL(
                        "INSERT INTO tasks VALUES (?, ?, ?, 0, ?, NULL, NULL, 1, 0)",
                        arrayOf(id, owner, "Existing task", "2026-11-29T00:00:00Z"),
                    )
                    old.version = 1
                    old.close()
                }
                Room
                    .databaseBuilder(context, RoutineDatabase::class.java, name)
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                    ).build()
                    .also { database ->
                        val task = database.tasks().all(owner).single()
                        assertEquals("Existing task", task.title)
                        assertEquals("once", task.frequency)
                        assertTrue(task.plannedDate != null)
                        database.close()
                    }
            } finally {
                assertTrue(context.deleteDatabase(name))
            }
        }
    }
}
