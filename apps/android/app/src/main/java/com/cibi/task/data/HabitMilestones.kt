package com.cibi.task.data

import java.time.LocalDate

/**
 * Streak goals for a habit.
 *
 * 1, 3, 5 and 7 are small early wins, which also make restarting after a slip feel reachable.
 * The later steps follow Lally et al. (2010, European Journal of Social Psychology): new daily
 * behaviours took 18 to 254 days to become automatic, with a median of 66, and missing a single
 * day did not materially set habit formation back.
 */
val habitMilestones = listOf(1, 3, 5, 7, 14, 21, 30, 45, 66, 90, 120, 180, 254, 365)

fun nextMilestone(streak: Int): Int = habitMilestones.firstOrNull { it > streak } ?: ((streak / 100) + 1) * 100

fun previousMilestone(streak: Int): Int = habitMilestones.lastOrNull { it <= streak } ?: 0

enum class HabitStage {
    NotStarted,
    FirstWeek,
    Building,
    BecomingAutomatic,
    Formed,
}

fun habitStage(streak: Int): HabitStage =
    when {
        streak <= 0 -> HabitStage.NotStarted
        streak < 7 -> HabitStage.FirstWeek
        streak < 21 -> HabitStage.Building
        streak < 66 -> HabitStage.BecomingAutomatic
        else -> HabitStage.Formed
    }

data class HabitProgress(
    val streak: Int,
    val best: Int,
    /** Every successful check-in ever. It never resets, so a slip doesn't erase past effort. */
    val successfulDays: Int,
    val next: Int,
    val previous: Int,
    val stage: HabitStage,
    /** A longer run happened before, so this is a fresh start. */
    val restarting: Boolean,
    /** The most recent check-in was a miss or a slip. */
    val justMissed: Boolean,
) {
    val daysToNext: Int get() = next - streak

    /** 0..1 progress between the last milestone reached and the next one. */
    val fraction: Float get() = ((streak - previous).toFloat() / (next - previous).coerceAtLeast(1)).coerceIn(0f, 1f)
}

fun habitProgress(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
): HabitProgress {
    val streak = habitStreak(habit, checkins, today)
    val own = checkins.filter { it.habitId == habit.id && LocalDate.parse(it.checkinDate) <= today }
    return HabitProgress(
        streak = streak.current,
        best = streak.best,
        successfulDays = own.count { it.succeeded },
        next = nextMilestone(streak.current),
        previous = previousMilestone(streak.current),
        stage = habitStage(streak.current),
        restarting = streak.best > streak.current && streak.current < 7,
        justMissed = own.maxByOrNull { it.checkinDate }?.succeeded == false,
    )
}
