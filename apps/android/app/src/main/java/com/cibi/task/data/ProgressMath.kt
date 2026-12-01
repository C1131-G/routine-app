package com.cibi.task.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class Streak(
    val current: Int,
    val best: Int,
)

fun weekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun dailyStreak(
    successfulDays: Set<LocalDate>,
    today: LocalDate,
): Streak {
    val days = successfulDays.filter { it <= today }.sorted()
    var best = 0
    var run = 0
    var previous: LocalDate? = null
    days.forEach { day ->
        run = if (previous?.plusDays(1) == day) run + 1 else 1
        best = maxOf(best, run)
        previous = day
    }
    var cursor = if (today in successfulDays) today else today.minusDays(1)
    var current = 0
    while (cursor in successfulDays) {
        current++
        cursor = cursor.minusDays(1)
    }
    return Streak(current, best)
}

fun habitStreak(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
): Streak {
    val first = LocalDate.parse(habit.startDate)
    if (first > today) return Streak(0, 0)
    if (habit.intervalDays != null) return roundStreak(habit, checkins, today)
    val entries = checkins.filter { it.habitId == habit.id }.associateBy { LocalDate.parse(it.checkinDate) }
    var day = first
    var run = 0
    var best = 0
    while (day <= today) {
        if (isHabitScheduled(habit, day)) {
            run = if (entries[day]?.succeeded == true) run + 1 else 0
            best = maxOf(best, run)
        }
        day = day.plusDays(1)
    }
    if (habit.archivedAt != null) return Streak(0, best)
    day = today
    while (day >= first && !isHabitScheduled(habit, day)) day = day.minusDays(1)
    if (day == today && entries[day] == null) {
        day = day.minusDays(1)
        while (day >= first && !isHabitScheduled(habit, day)) day = day.minusDays(1)
    }
    var current = 0
    while (day >= first) {
        if (isHabitScheduled(habit, day)) {
            if (entries[day]?.succeeded != true) break
            current++
        }
        day = day.minusDays(1)
    }
    return Streak(current, best)
}

/**
 * Streak for an every-N-days habit, counted in rounds. The round still running never breaks the
 * streak; it adds one as soon as it is done.
 */
private fun roundStreak(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
): Streak {
    val doneRounds =
        checkins
            .filter { it.habitId == habit.id && it.succeeded && LocalDate.parse(it.checkinDate) <= today }
            .map { habitRoundIndex(habit, LocalDate.parse(it.checkinDate)) }
            .filter { it >= 0 }
            .toSet()
    val last = habitRoundIndex(habit, today)
    var run = 0
    var best = 0
    for (round in 0..last) {
        if (round in doneRounds) {
            run++
            best = maxOf(best, run)
        } else if (round < last) {
            run = 0
        }
    }
    return Streak(if (habit.archivedAt != null) 0 else run, best)
}

data class WeeklySummary(
    val plannedTasks: Int,
    val completedTasks: Int,
    val scheduledHabitCheckins: Int,
    val successfulHabitCheckins: Int,
    val dailyReviews: Int,
)

fun weeklySummary(
    start: LocalDate,
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>,
    checkins: List<HabitCheckin>,
    reviews: List<DailyReview>,
    through: LocalDate = start.plusDays(6),
): WeeklySummary {
    val end = start.plusDays(6)
    val weekTasks = tasks.filter { it.plannedDate?.let { date -> LocalDate.parse(date) in start..end } == true }
    val days = (0L..6L).map { start.plusDays(it) }.filter { it <= through }
    val scheduled = habits.sumOf { habit -> days.count { isHabitDue(habit, checkins, it) } }
    val success =
        checkins.count { entry ->
            entry.succeeded &&
                LocalDate.parse(entry.checkinDate) in start..end &&
                habits.any { it.id == entry.habitId && isHabitDue(it, checkins, LocalDate.parse(entry.checkinDate)) }
        }
    return WeeklySummary(
        plannedTasks = weekTasks.size,
        completedTasks = weekTasks.count { it.isDone },
        scheduledHabitCheckins = scheduled,
        successfulHabitCheckins = success,
        dailyReviews = reviews.count { LocalDate.parse(it.reviewDate) in start..end },
    )
}
