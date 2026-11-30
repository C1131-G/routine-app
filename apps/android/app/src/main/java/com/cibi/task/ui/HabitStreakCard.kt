@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cibi.task.data.HabitProgress
import com.cibi.task.data.HabitStage
import com.cibi.task.data.habitMilestones

/** Big streak number, progress to the next milestone, the milestone ladder and one line of guidance. */
@Composable
fun HabitStreakCard(
    progress: HabitProgress,
    quit: Boolean,
    modifier: Modifier = Modifier,
) {
    val streakColor by animateColorAsState(
        if (progress.streak > 0) Apple.colors.orange else Apple.colors.secondaryLabel,
        Apple.settle(),
        label = "streakColor",
    )
    // Reaching a milestone is worth a confirming tap in the hand, once, when it happens.
    val haptics = LocalHapticFeedback.current
    var lastStreak by remember { mutableIntStateOf(progress.streak) }
    LaunchedEffect(progress.streak) {
        if (progress.streak > lastStreak && progress.streak in habitMilestones) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
        lastStreak = progress.streak
    }
    InsetGroup(modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier =
                        Modifier.weight(1f).clearAndSetSemantics {
                            contentDescription = "${progress.streak} ${if (quit) "days free" else "day streak"}"
                        },
                ) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = streakColor,
                        modifier = Modifier.size(44.dp).padding(bottom = 4.dp),
                    )
                    AnimatedCount(
                        value = progress.streak,
                        style = TextStyle(fontSize = 44.sp, lineHeight = 46.sp),
                        color = streakColor,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (quit) "days free" else "day streak",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Apple.colors.secondaryLabel,
                        modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Best ${progress.best}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${progress.successfulDays} ${if (quit) "days free" else "days done"} in total",
                        style = MaterialTheme.typography.bodySmall,
                        color = Apple.colors.secondaryLabel,
                    )
                }
            }
            Text(stageLabel(progress.stage, quit), style = MaterialTheme.typography.titleMedium)
            MilestoneBar(progress)
            MilestoneLadder(progress)
            Text(guidance(progress, quit), style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
        }
    }
}

@Composable
private fun MilestoneBar(progress: HabitProgress) {
    val fraction = rememberFill(progress.fraction, delayMillis = 150)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Apple.colors.fill),
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primary),
            )
        }
        Text(
            "${progress.daysToNext} more ${if (progress.daysToNext == 1) "day" else "days"} to reach ${progress.next}",
            style = MaterialTheme.typography.bodySmall,
            color = Apple.colors.secondaryLabel,
        )
    }
}

/** Six steps of the ladder around the next goal: reached ones orange, the next one outlined. */
@Composable
private fun MilestoneLadder(progress: HabitProgress) {
    val ladder = (habitMilestones + progress.next).distinct().sorted()
    val nextIndex = ladder.indexOf(progress.next)
    val start = (nextIndex - 2).coerceIn(0, (ladder.size - 6).coerceAtLeast(0))
    val shown = ladder.drop(start).take(6)
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        shown.forEach { goal ->
            val reached = progress.streak >= goal
            val isNext = goal == progress.next
            val circleColor by animateColorAsState(
                if (reached) {
                    Apple.colors.orange
                } else if (isNext) {
                    Color.Transparent
                } else {
                    Apple.colors.fill
                },
                Apple.settle(),
                label = "milestoneFill",
            )
            val pop = rememberPop(reached, key = goal)
            val description =
                when {
                    reached -> "$goal days reached"
                    isNext -> "$goal days, next goal"
                    else -> "$goal days, later goal"
                }
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(40.dp)
                        .scale(pop)
                        .clip(CircleShape)
                        .background(circleColor)
                        .then(if (isNext) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                        .semantics { contentDescription = description },
            ) {
                Text(
                    goal.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (reached || isNext) FontWeight.SemiBold else FontWeight.Normal,
                    color =
                        when {
                            reached -> Color.White
                            isNext -> MaterialTheme.colorScheme.primary
                            else -> Apple.colors.secondaryLabel
                        },
                )
            }
        }
    }
}

fun stageLabel(
    stage: HabitStage,
    quit: Boolean,
): String =
    when (stage) {
        HabitStage.NotStarted -> "Getting started"
        HabitStage.FirstWeek -> "First week"
        HabitStage.Building -> "Building the routine"
        HabitStage.BecomingAutomatic -> "Becoming automatic"
        HabitStage.Formed -> if (quit) "Left behind" else "Habit formed"
    }

private fun guidance(
    progress: HabitProgress,
    quit: Boolean,
): String =
    when {
        progress.justMissed ->
            if (quit) {
                "One slip doesn't erase your progress. Try not to slip twice in a row."
            } else {
                "One miss doesn't undo your progress. Try not to miss twice in a row."
            }
        progress.restarting -> "Fresh start: aim for 1 day, then 3, 5 and 7. Your best so far is ${progress.best}."
        progress.streak == 0 -> "Your first goal is 1 day. Small, steady wins build the habit."
        progress.stage == HabitStage.FirstWeek -> "The first week is the hardest. Keep the same cue each day."
        progress.stage == HabitStage.Building -> "Repeating it in the same situation is what makes it stick."
        progress.stage == HabitStage.BecomingAutomatic -> "It's getting easier. Many habits take around 66 days to feel automatic."
        else -> "This is part of your routine now. Keep it going."
    }
