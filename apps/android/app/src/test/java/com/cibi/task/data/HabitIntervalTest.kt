package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitIntervalTest {
    private val haircut =
        HabitEntity(
            id = "cut",
            ownerId = "owner",
            title = "Haircut",
            kind = "build",
            cue = "",
            daysMask = 127,
            startDate = "2026-11-01",
            updatedAt = "2026-11-01T00:00:00Z",
            intervalDays = 15,
        )

    private fun day(text: String) = LocalDate.parse(text)

    private fun done(date: String) = HabitCheckin("c$date", "owner", "cut", date, true, "", "2026-11-01T00:00:00Z")

    @Test
    fun roundsRunFifteenDaysFromTheStart() {
        assertEquals(day("2026-11-01")..day("2026-11-15"), habitRound(haircut, day("2026-11-09")))
        assertEquals(day("2026-11-16")..day("2026-11-30"), habitRound(haircut, day("2026-11-16")))
    }

    @Test
    fun anyDayOfTheRoundCanBeTheOne() {
        assertTrue(isHabitScheduled(haircut, day("2026-11-03")))
        assertFalse(isHabitScheduled(haircut, day("2026-10-31")))
        val checkins = listOf(done("2026-11-12"))
        assertEquals(day("2026-11-12"), habitRoundDoneOn(haircut, checkins, day("2026-11-14")))
        assertNull(habitRoundDoneOn(haircut, checkins, day("2026-11-20")))
    }

    @Test
    fun countsOncePerRoundOnTheDayDoneOrTheLastDay() {
        val checkins = listOf(done("2026-11-12"))
        assertTrue(isHabitDue(haircut, checkins, day("2026-11-12")))
        assertFalse(isHabitDue(haircut, checkins, day("2026-11-15")))
        assertFalse(isHabitDue(haircut, checkins, day("2026-11-20")))
        assertTrue(isHabitDue(haircut, checkins, day("2026-11-30")))
    }

    @Test
    fun streakCountsRoundsAndTheOpenRoundNeverBreaksIt() {
        val checkins = listOf(done("2026-11-14"), done("2026-11-18"))
        // Two rounds done; the third (from 1 Dec) is still open.
        assertEquals(Streak(2, 2), habitStreak(haircut, checkins, day("2026-12-05")))
        // Missing the whole third round breaks it once the round is over.
        assertEquals(Streak(0, 2), habitStreak(haircut, checkins, day("2026-12-20")))
    }

    @Test
    fun labelsTheSchedule() {
        assertEquals("Every 15 days", habitScheduleLabel(127, 15))
        assertEquals("Every day", habitScheduleLabel(127, null))
        assertEquals("Mon, Wed", habitScheduleLabel(0b101, null))
    }
}
