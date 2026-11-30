package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HabitMilestonesTest {
    private val today = LocalDate.parse("2026-11-30")
    private val habit = HabitEntity("h", "owner", "Walk", "build", "", 127, "2026-11-01", updatedAt = "2026-11-01T00:00:00Z")

    private fun checkin(
        daysAgo: Long,
        succeeded: Boolean,
    ) = HabitCheckin("c$daysAgo", "owner", "h", today.minusDays(daysAgo).toString(), succeeded, "", "2026-11-30T00:00:00Z")

    @Test
    fun earlyMilestonesAreSmallSteps() {
        assertEquals(1, nextMilestone(0))
        assertEquals(3, nextMilestone(1))
        assertEquals(5, nextMilestone(3))
        assertEquals(7, nextMilestone(5))
        assertEquals(21, nextMilestone(14))
        assertEquals(66, nextMilestone(45))
        assertEquals(500, nextMilestone(400))
    }

    @Test
    fun aSlipRestartsTheLadderButKeepsTotalDays() {
        // Ten good days, one slip yesterday, a fresh success today.
        val entries = (2L..11L).map { checkin(it, true) } + checkin(1, false) + checkin(0, true)
        val progress = habitProgress(habit, entries, today)
        assertEquals(1, progress.streak)
        assertEquals(10, progress.best)
        assertEquals(11, progress.successfulDays)
        assertEquals(3, progress.next)
        assertTrue(progress.restarting)
        assertFalse(progress.justMissed)
    }

    @Test
    fun aMissIsFlaggedSoTheAppCanSayDontMissTwice() {
        val progress = habitProgress(habit, listOf(checkin(1, true), checkin(0, false)), today)
        assertTrue(progress.justMissed)
        assertEquals(HabitStage.NotStarted, progress.stage)
    }
}
