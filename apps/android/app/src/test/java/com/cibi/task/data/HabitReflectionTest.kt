package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitReflectionTest {
    private fun checkin(
        succeeded: Boolean,
        note: String,
    ) = HabitCheckin("id", "owner", "habit", "2026-11-30", succeeded, note, "2026-11-30T09:00:00Z")

    @Test
    fun achievedNoteRoundTrips() {
        val note = encodeHabitReflection(true, HabitReflection(achievement = "  Prepared my shoes  "))
        assertEquals("Prepared my shoes", note)
        assertEquals("Prepared my shoes", checkin(true, note).reflection().achievement)
    }

    @Test
    fun missedReflectionKeepsObstacleAndNextStepSeparate() {
        val note = encodeHabitReflection(false, HabitReflection(obstacle = "After work, I felt tired", nextTime = "Walk before work"))
        assertEquals("After work, I felt tired", checkin(false, note).reflection().obstacle)
        assertEquals("Walk before work", checkin(false, note).reflection().nextTime)
    }

    @Test
    fun olderMissedNotesRemainReadable() {
        assertEquals("Alarm did not ring", checkin(false, "Alarm did not ring").reflection().obstacle)
    }

    @Test
    fun encodedReflectionFitsExistingNoteStorage() {
        val note = encodeHabitReflection(false, HabitReflection(obstacle = "a\n".repeat(200), nextTime = "b\n".repeat(200)))
        assertTrue(note.length <= 1000)
        checkin(false, note).reflection()
    }
}
