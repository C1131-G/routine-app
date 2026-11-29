package com.cibi.task.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitScheduleTest {
    private val habit =
        HabitEntity(
            id = "habit",
            ownerId = "owner",
            title = "Walk",
            kind = "build",
            cue = "After lunch",
            daysMask = 31,
            startDate = "2026-11-30",
            updatedAt = "2026-11-29T00:00:00Z",
        )

    @Test
    fun checksStartDateAndSelectedDays() {
        assertFalse(isHabitScheduled(habit, LocalDate.parse("2026-11-29")))
        assertTrue(isHabitScheduled(habit, LocalDate.parse("2026-11-30")))
        assertFalse(isHabitScheduled(habit, LocalDate.parse("2026-12-05")))
    }

    @Test
    fun archiveStopsNewCheckins() {
        val archived = habit.copy(archivedAt = "2026-12-03T00:00:00Z")
        assertTrue(isHabitScheduled(archived, LocalDate.parse("2026-12-02")))
        assertFalse(isHabitScheduled(archived, LocalDate.parse("2026-12-04")))
    }
}
