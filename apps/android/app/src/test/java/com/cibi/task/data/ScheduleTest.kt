package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ScheduleTest {
    @Test
    fun weekdaysSkipWeekend() {
        assertEquals(LocalDate.parse("2026-11-30"), nextRepeatDate(LocalDate.parse("2026-11-27"), "weekdays"))
    }

    @Test
    fun weeklyKeepsWeekday() {
        assertEquals(LocalDate.parse("2026-12-04"), nextRepeatDate(LocalDate.parse("2026-11-27"), "weekly"))
    }

    @Test
    fun customDaysJumpToTheNextChosenDay() {
        // Mon, Wed, Fri = bits 0, 2, 4.
        val monWedFri = weeklyFrequency(0b10101, LocalDate.parse("2026-11-30"))
        assertEquals("days:21", monWedFri)
        assertEquals(LocalDate.parse("2026-12-02"), nextRepeatDate(LocalDate.parse("2026-11-30"), monWedFri))
        assertEquals(LocalDate.parse("2026-12-07"), nextRepeatDate(LocalDate.parse("2026-12-04"), monWedFri))
        assertEquals("3× a week · Mon, Wed, Fri", repeatLabel(monWedFri, LocalDate.parse("2026-11-30")))
    }

    @Test
    fun oneDayMatchingTheTaskStaysPlainWeekly() {
        val monday = LocalDate.parse("2026-11-30")
        assertEquals("weekly", weeklyFrequency(dayBit(monday), monday))
        assertEquals("daily", weeklyFrequency(127, monday))
        assertEquals(dayBit(monday), weeklyDaysMask("weekly", monday))
    }

    @Test
    fun onceDoesNotRepeat() {
        assertNull(nextRepeatDate(LocalDate.parse("2026-11-27"), "once"))
    }
}
