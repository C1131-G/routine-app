package com.cibi.task.data

import java.time.LocalDate

fun nextRepeatDate(
    day: LocalDate,
    frequency: String,
): LocalDate? {
    val next = day.plusDays(1)
    return when (frequency) {
        "daily" -> next
        "weekdays" -> generateSequence(next) { it.plusDays(1) }.first { it.dayOfWeek.value <= 5 }
        "weekly" -> day.plusDays(7)
        else -> null
    }
}
