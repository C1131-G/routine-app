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
    fun onceDoesNotRepeat() {
        assertNull(nextRepeatDate(LocalDate.parse("2026-11-27"), "once"))
    }
}
