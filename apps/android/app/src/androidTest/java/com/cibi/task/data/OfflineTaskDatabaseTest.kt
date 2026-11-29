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
                )

            try {
                Room.databaseBuilder(context, RoutineDatabase::class.java, databaseName).build().also { database ->
                    database.tasks().upsert(task)
                    database.close()
                }

                Room.databaseBuilder(context, RoutineDatabase::class.java, databaseName).build().also { database ->
                    assertEquals(task, database.tasks().all(task.ownerId).single())
                    assertEquals(1, database.tasks().pendingCount(task.ownerId))
                    database.close()
                }
            } finally {
                assertTrue(context.deleteDatabase(databaseName))
            }
        }
    }
}
