package com.cibi.task.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Allowed every-N-days spans: every 2 days up to once a year. */
val HABIT_INTERVALS = 2..365

/** Inside the habit's life: on or after its start and before it was archived. */
private fun isHabitActive(
    habit: HabitEntity,
    day: LocalDate,
): Boolean {
    if (day < LocalDate.parse(habit.startDate)) return false
    val archivedDay = habit.archivedAt?.let { Instant.parse(it).atZone(ZoneId.systemDefault()).toLocalDate() }
    return archivedDay == null || day < archivedDay
}

/**
 * Whether a check-in can land on [day]. Weekday habits use their days; an every-N-days habit can
 * be done on any day of its round, so a haircut a day early still counts.
 */
fun isHabitScheduled(
    habit: HabitEntity,
    day: LocalDate,
): Boolean {
    if (!isHabitActive(habit, day)) return false
    if (habit.intervalDays != null) return true
    val bit = 1 shl (day.dayOfWeek.value - 1)
    return habit.daysMask and bit != 0
}

/** Which round [day] falls in for an every-N-days habit, counted from 0 at the start date. */
fun habitRoundIndex(
    habit: HabitEntity,
    day: LocalDate,
): Long = Math.floorDiv(ChronoUnit.DAYS.between(LocalDate.parse(habit.startDate), day), requireNotNull(habit.intervalDays).toLong())

/** First and last day of the round that holds [day]. */
fun habitRound(
    habit: HabitEntity,
    day: LocalDate,
): ClosedRange<LocalDate> {
    val length = requireNotNull(habit.intervalDays).toLong()
    val first = LocalDate.parse(habit.startDate).plusDays(habitRoundIndex(habit, day) * length)
    return first..first.plusDays(length - 1)
}

/** The day this round was done, if it was. */
fun habitRoundDoneOn(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    day: LocalDate,
): LocalDate? {
    val round = habitRound(habit, day)
    return checkins
        .filter { it.habitId == habit.id && it.succeeded }
        .map { LocalDate.parse(it.checkinDate) }
        .filter { it in round }
        .minOrNull()
}

/**
 * Whether the habit counts on [day] in day and week summaries. Weekday habits count on their days.
 * An every-N-days habit counts once per round: on the day it was done, or on the round's last day.
 */
fun isHabitDue(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    day: LocalDate,
): Boolean {
    if (!isHabitScheduled(habit, day)) return false
    if (habit.intervalDays == null) return true
    return day == (habitRoundDoneOn(habit, checkins, day) ?: habitRound(habit, day).endInclusive)
}

/** "Every day", "Mon, Wed, Fri" or "Every 15 days". */
fun habitScheduleLabel(
    daysMask: Int,
    intervalDays: Int?,
): String =
    when {
        intervalDays != null -> "Every $intervalDays days"
        daysMask == 127 -> "Every day"
        daysMask == 31 -> "Weekdays"
        else ->
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                .filterIndexed { index, _ -> daysMask and (1 shl index) != 0 }
                .joinToString(", ")
    }
