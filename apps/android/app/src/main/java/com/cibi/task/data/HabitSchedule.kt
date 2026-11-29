package com.cibi.task.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun isHabitScheduled(
    habit: HabitEntity,
    day: LocalDate,
): Boolean {
    if (day < LocalDate.parse(habit.startDate)) return false
    val archivedDay = habit.archivedAt?.let { Instant.parse(it).atZone(ZoneId.systemDefault()).toLocalDate() }
    if (archivedDay != null && day >= archivedDay) return false
    val bit = 1 shl (day.dayOfWeek.value - 1)
    return habit.daysMask and bit != 0
}
