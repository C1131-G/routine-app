@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cibi.task.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Done/total for one day's plan, or null when nothing was planned. */
data class DayProgress(
    val done: Int,
    val notDone: Int,
    val total: Int,
) {
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
    val open: Int get() = total - done - notDone
}

/**
 * The week around the selected day, as in the iOS Calendar and Fitness apps. Each day carries a
 * small ring showing how much of its plan is done. Swipe or use the arrows to change week; the
 * month label opens the full date picker.
 */
@Composable
fun WeekStrip(
    selected: LocalDate,
    today: LocalDate,
    progressFor: (LocalDate) -> DayProgress?,
    onSelect: (LocalDate) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val week = weekStart(selected)
    // The swipe handler outlives taps within a week, so it reads the latest selection.
    val currentSelected by rememberUpdatedState(selected)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            CalendarPickerButton(
                date = selected,
                onDateSelected = onSelect,
                label = selected.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onSelect(selected.minusWeeks(1)) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous week",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = { onSelect(selected.plusWeeks(1)) }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next week",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        AnimatedContent(
            targetState = week,
            transitionSpec = { slideAlong(forward = targetState > initialState) },
            label = "week",
        ) { shownWeek ->
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        // A sideways swipe moves a whole week, keeping the same weekday selected.
                        .pointerInput(shownWeek) {
                            var travelled = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { travelled = 0f },
                                onHorizontalDrag = { _, amount -> travelled += amount },
                                onDragEnd = {
                                    when {
                                        travelled < -60f -> onSelect(currentSelected.plusWeeks(1))
                                        travelled > 60f -> onSelect(currentSelected.minusWeeks(1))
                                    }
                                },
                            )
                        },
            ) {
                (0L..6L).map(shownWeek::plusDays).forEach { day ->
                    DayChip(
                        day = day,
                        isSelected = day == selected,
                        isToday = day == today,
                        progress = progressFor(day),
                        onClick = {
                            if (day != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(day)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayChip(
    day: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    progress: DayProgress?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val fill by animateColorAsState(if (isSelected) primary else Color.Transparent, Apple.settle(), label = "dayFill")
    val number =
        when {
            isSelected -> Color.White
            isToday -> primary
            else -> MaterialTheme.colorScheme.onSurface
        }
    val ring = rememberFill(progress?.fraction ?: 0f)
    val track = Apple.colors.fill
    val green = Apple.colors.green
    val description =
        day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) +
            (if (isToday) ", today" else "") +
            (progress?.let { ", ${it.done} of ${it.total} done" } ?: ", nothing planned")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .heightIn(min = 64.dp)
                .selectable(selected = isSelected, role = Role.Tab, onClick = onClick)
                .semantics { contentDescription = description },
    ) {
        Text(
            day.format(DateTimeFormatter.ofPattern("EEEEE")),
            style = MaterialTheme.typography.labelSmall,
            color = if (isToday) primary else Apple.colors.secondaryLabel,
            modifier = Modifier.clearAndSetSemantics { },
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 4.dp).size(40.dp)) {
            if (progress != null) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 3.dp.toPx()
                    drawCircle(track, radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
                    if (ring > 0f) {
                        drawArc(
                            green,
                            -90f,
                            360f * ring,
                            false,
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(32.dp).clip(CircleShape).background(fill),
            ) {
                Text(
                    day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal,
                    color = number,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }
    }
}

/**
 * The day at a glance: a ring with the share done, plain words for what is left, and a small
 * reward when everything is done.
 */
@Composable
fun DayProgressCard(
    progress: DayProgress,
    isToday: Boolean,
) {
    val allDone = progress.total > 0 && progress.done == progress.total
    val haptics = LocalHapticFeedback.current
    val previous = remember { booleanArrayOf(allDone) }
    LaunchedEffect(allDone) {
        if (allDone && !previous[0]) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        previous[0] = allDone
    }
    InsetGroup {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            ProgressRingBadge(progress.done, progress.total, size = 64.dp, stroke = 8.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    when {
                        allDone -> if (isToday) "All done for today" else "All done"
                        else -> "${progress.done} of ${progress.total} done"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    when {
                        allDone -> "Nice work. Everything on the plan is finished."
                        progress.open == 0 -> "Every task has an outcome. Ready to review the day."
                        progress.notDone > 0 -> "${progress.open} left · ${progress.notDone} not done"
                        else -> "${progress.open} left"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Apple.colors.secondaryLabel,
                )
            }
        }
    }
}

/**
 * A ring that fills with progress and shows the count inside; when everything is done it turns
 * green and shows a tick with a small pop. Used by the day card and the steps sheet.
 */
@Composable
fun ProgressRingBadge(
    done: Int,
    total: Int,
    size: Dp,
    stroke: Dp,
) {
    val allDone = total > 0 && done == total
    val pop = rememberPop(allDone)
    val ring = rememberFill(if (total == 0) 0f else done.toFloat() / total, delayMillis = 100)
    val ringColor by animateColorAsState(
        if (allDone) Apple.colors.green else MaterialTheme.colorScheme.primary,
        Apple.settle(),
        label = "progressRing",
    )
    val track = Apple.colors.fill
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(size).scale(pop)) {
        Canvas(Modifier.fillMaxSize()) {
            val width = stroke.toPx()
            drawCircle(track, radius = this.size.minDimension / 2 - width / 2, style = Stroke(width))
            if (ring > 0f) {
                drawArc(
                    ringColor,
                    -90f,
                    360f * ring,
                    false,
                    topLeft = Offset(width / 2, width / 2),
                    size = Size(this.size.width - width, this.size.height - width),
                    style = Stroke(width, cap = StrokeCap.Round),
                )
            }
        }
        if (allDone) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = Apple.colors.green, modifier = Modifier.size(size * 0.44f))
        } else {
            AnimatedCount(done, MaterialTheme.typography.titleMedium, MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        }
    }
}
