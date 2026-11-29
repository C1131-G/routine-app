package com.cibi.task.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class OfflineTaskDatabaseTest {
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
                Room.databaseBuilder(context, RoutineDatabase::class.java, name).addMigrations(MIGRATION_1_2).build().also { database ->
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
