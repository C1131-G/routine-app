package com.cibi.task.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RoutineImportTest {
    private val oldOwner = "old-account"
    private val newOwner = "new-account"

    private val task =
        TaskEntity(
            id = "task-1",
            ownerId = oldOwner,
            title = "Pay rent",
            isDone = true,
            updatedAt = "2026-11-30T10:00:00Z",
            lastSyncedAt = "2026-11-30T10:00:00Z",
            seriesId = "series-1",
        )
    private val habit =
        HabitEntity(
            id = "habit-1",
            ownerId = oldOwner,
            title = "Haircut",
            kind = "build",
            cue = "",
            daysMask = 127,
            startDate = "2026-11-01",
            updatedAt = "2026-11-30T10:00:00Z",
            lastSyncedAt = "2026-11-30T10:00:00Z",
            intervalDays = 15,
        )
    private val checkin = HabitCheckin("c1", oldOwner, "habit-1", "2026-11-14", true, "", "2026-11-30T10:00:00Z", lastSyncedAt = "x")
    private val daily = DailyReview("d1", oldOwner, "2026-11-30", "Good day", "2026-11-30T10:00:00Z", lastSyncedAt = "x")
    private val weekly = WeeklyReview("w1", oldOwner, "2026-11-23", "Mornings", "Sleep", "2026-11-30T10:00:00Z", lastSyncedAt = "x")
    private val export =
        RoutineExport(2, "2026-12-01T00:00:00Z", listOf(task), listOf(daily), listOf(habit), listOf(checkin), listOf(weekly))
    private val empty = LocalRows(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

    @Test
    fun movesEverythingToTheNewAccountAndQueuesItForUpload() {
        val plan = planImport(export, newOwner, empty)
        val all = plan.tasks + plan.habits + plan.habitCheckins + plan.dailyReviews + plan.weeklyReviews
        assertEquals(5, all.size)
        plan.tasks.forEach {
            assertEquals(newOwner, it.ownerId)
            assertTrue(it.pending)
            assertNull(it.lastSyncedAt)
        }
        assertTrue(plan.habits.single().pending && plan.habits.single().ownerId == newOwner)
        assertNull(plan.habitCheckins.single().lastSyncedAt)
        assertNull(plan.dailyReviews.single().lastSyncedAt)
        assertNull(plan.weeklyReviews.single().lastSyncedAt)
        assertEquals(15, plan.habits.single().intervalDays)
    }

    @Test
    fun anotherAccountsRowsGetNewIdsThatStayLinked() {
        val plan = planImport(export, newOwner, empty)
        val newHabit = plan.habits.single()
        assertNotEquals("habit-1", newHabit.id)
        assertEquals(newHabit.id, plan.habitCheckins.single().habitId)
        val expectedCheckin = UUID.nameUUIDFromBytes("habit:${newHabit.id}:2026-11-14".toByteArray()).toString()
        assertEquals(expectedCheckin, plan.habitCheckins.single().id)
        assertNotEquals("task-1", plan.tasks.single().id)
        assertNotEquals("series-1", plan.tasks.single().seriesId)
        // The same file twice gives the same ids, so a second import updates rather than duplicates.
        assertEquals(plan, planImport(export, newOwner, empty))
    }

    @Test
    fun theSameAccountKeepsItsIds() {
        val plan = planImport(export, oldOwner, empty)
        assertEquals("task-1", plan.tasks.single().id)
        assertEquals("habit-1", plan.habits.single().id)
        assertEquals("series-1", plan.tasks.single().seriesId)
    }

    @Test
    fun keepsNewerRowsAlreadyOnThePhone() {
        val first = planImport(export, newOwner, empty)
        val newerHere =
            LocalRows(
                first.tasks.map { it.copy(updatedAt = "2026-12-01T00:00:00Z") },
                listOf(daily.copy(id = "mine", ownerId = newOwner, updatedAt = "2026-12-01T00:00:00Z")),
                first.habits,
                emptyList(),
                emptyList(),
            )
        val plan = planImport(export, newOwner, newerHere)
        assertTrue(plan.tasks.isEmpty())
        assertTrue(plan.habits.isEmpty())
        assertTrue(plan.dailyReviews.isEmpty())
        assertEquals(1, plan.habitCheckins.size)
    }

    @Test
    fun anOlderCopyOnThePhoneIsReplacedButKeepsItsSyncMarker() {
        val here = daily.copy(id = "mine", ownerId = newOwner, updatedAt = "2026-11-01T00:00:00Z", lastSyncedAt = "2026-11-01T00:00:00Z")
        val plan = planImport(export, newOwner, LocalRows(emptyList(), listOf(here), emptyList(), emptyList(), emptyList()))
        val review = plan.dailyReviews.single()
        assertEquals("mine", review.id)
        assertEquals("Good day", review.note)
        assertEquals("2026-11-01T00:00:00Z", review.lastSyncedAt)
    }

    @Test
    fun readsAnExportAndRejectsOtherFiles() {
        assertEquals(export, parseExport(Json.encodeToString(export)))
        assertTrue(runCatching { parseExport("{\"hello\":1}") }.exceptionOrNull() is ImportException)
        val future = Json.encodeToString(export.copy(formatVersion = 99))
        assertTrue(runCatching { parseExport(future) }.exceptionOrNull() is ImportException)
    }
}
