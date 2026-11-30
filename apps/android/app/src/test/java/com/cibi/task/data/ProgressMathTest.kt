package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ProgressMathTest {
    private val habit =
        HabitEntity(
            id = "habit",
            ownerId = "owner",
            title = "Walk",
            kind = "build",
            cue = "After lunch",
            daysMask = 31,
            startDate = "2026-11-23",
            updatedAt = "2026-11-23T00:00:00Z",
        )

    private fun checkin(
        day: String,
        succeeded: Boolean,
    ) = HabitCheckin(
        id = day,
        ownerId = "owner",
        habitId = "habit",
        checkinDate = day,
        succeeded = succeeded,
        note = "",
        updatedAt = "2026-11-30T00:00:00Z",
    )

    @Test
    fun todayWithoutCheckinKeepsYesterdayStreak() {
        val result =
            habitStreak(
                habit,
                listOf(checkin("2026-11-26", true), checkin("2026-11-27", true)),
                LocalDate.parse("2026-11-30"),
            )
        assertEquals(2, result.current)
        assertEquals(2, result.best)
    }

    @Test
    fun explicitMissResetsCurrentStreak() {
        val result =
            habitStreak(
                habit,
                listOf(checkin("2026-11-27", true), checkin("2026-11-30", false)),
                LocalDate.parse("2026-11-30"),
            )
        assertEquals(0, result.current)
        assertEquals(1, result.best)
    }

    @Test
    fun missingScheduledDayBreaksStreakButUnscheduledDaysDoNot() {
        val result =
            habitStreak(
                habit,
                listOf(
                    checkin("2026-11-23", true),
                    checkin("2026-11-25", true),
                    checkin("2026-11-27", true),
                    checkin("2026-11-30", true),
                ),
                LocalDate.parse("2026-11-30"),
            )
        assertEquals(Streak(2, 2), result)
    }

    @Test
    fun missingReviewDayBreaksReviewStreak() {
        assertEquals(
            Streak(0, 1),
            dailyStreak(setOf(LocalDate.parse("2026-11-27"), LocalDate.parse("2026-11-29")), LocalDate.parse("2026-12-01")),
        )
    }

    @Test
    fun dailyReviewStreakUsesDistinctDaysWithTodayGrace() {
        assertEquals(
            Streak(2, 2),
            dailyStreak(setOf(LocalDate.parse("2026-11-28"), LocalDate.parse("2026-11-29")), LocalDate.parse("2026-11-30")),
        )
    }

    @Test
    fun weeklySummaryCountsSavedActivity() {
        val task = TaskEntity("task", "owner", "Walk", true, "2026-11-24T00:00:00Z", plannedDate = "2026-11-24")
        val review = DailyReview("review", "owner", "2026-11-24", "Good day", "2026-11-24T00:00:00Z")
        assertEquals(
            WeeklySummary(1, 1, 5, 1, 1),
            weeklySummary(
                LocalDate.parse("2026-11-23"),
                listOf(task),
                listOf(habit),
                listOf(checkin("2026-11-24", true)),
                listOf(review),
            ),
        )
    }

    @Test
    fun currentWeekOnlyCountsElapsedHabitDays() {
        val monday = LocalDate.parse("2026-11-30")
        assertEquals(monday, weekStart(monday.plusDays(3)))
        val summary = weeklySummary(monday, emptyList(), listOf(habit), emptyList(), emptyList(), through = monday)
        assertEquals(1, summary.scheduledHabitCheckins)
    }
}
