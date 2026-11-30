@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

enum class ActivityState {
    Done,
    Partial,
    Missed,
    Empty,
    Unscheduled,
    Future,
}

private val weekdayInitials = listOf("M", "T", "W", "T", "F", "S", "S")

/**
 * A month calendar in the style of a streak calendar. Done days are orange circles,
 * and consecutive done days in a week join into one bar so streaks read at a glance.
 */
@Composable
fun ActivityCalendar(
    today: LocalDate,
    selectedDate: LocalDate?,
    stateFor: (LocalDate) -> ActivityState,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentMonth = YearMonth.from(today)
    var monthText by rememberSaveable { mutableStateOf(currentMonth.toString()) }
    val month = YearMonth.parse(monthText)
    LaunchedEffect(selectedDate) {
        if (selectedDate != null && YearMonth.from(selectedDate) != month) {
            monthText = minOf(YearMonth.from(selectedDate), currentMonth).toString()
        }
    }
    val first = month.atDay(1)
    val stateOf: (LocalDate) -> ActivityState = { date -> if (date > today) ActivityState.Future else stateFor(date) }
    val monthDays = (1..month.lengthOfMonth()).map(month::atDay).filter { it <= today }
    val done = monthDays.count { stateOf(it) == ActivityState.Done }
    val missed = monthDays.count { stateOf(it) == ActivityState.Missed }

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 8.dp)) {
            Column(modifier = Modifier.weight(1f).semantics { heading() }) {
                Text(
                    first.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "$done done" + if (missed > 0) " · $missed missed" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apple.colors.secondaryLabel,
                )
            }
            IconButton(onClick = {
                val previous = month.minusMonths(1)
                monthText = previous.toString()
                onSelect(previous.atEndOfMonth())
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous month",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = {
                    val next = month.plusMonths(1)
                    monthText = next.toString()
                    onSelect(minOf(next.atEndOfMonth(), today))
                },
                enabled = month < currentMonth,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next month",
                    tint = if (month < currentMonth) MaterialTheme.colorScheme.primary else Apple.colors.tertiaryLabel,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            weekdayInitials.forEach { initial ->
                Text(
                    initial,
                    style = MaterialTheme.typography.labelSmall,
                    color = Apple.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        // Changing month slides the grid the way time moved; the header stays put.
        AnimatedContent(
            targetState = month,
            transitionSpec = { slideAlong(forward = targetState > initialState) },
            label = "calendarMonth",
        ) { shownMonth ->
            val shownBlanks = shownMonth.atDay(1).dayOfWeek.value - 1
            val shownRows = (shownBlanks + shownMonth.lengthOfMonth() + 6) / 7
            Column {
                repeat(shownRows) { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        repeat(7) { column ->
                            val dayNumber = row * 7 + column - shownBlanks + 1
                            if (dayNumber !in 1..shownMonth.lengthOfMonth()) {
                                Spacer(Modifier.weight(1f).height(48.dp))
                            } else {
                                val date = shownMonth.atDay(dayNumber)
                                val state = stateOf(date)
                                // Join a done day to its done neighbours in the same week row.
                                val joinStart =
                                    column > 0 &&
                                        dayNumber > 1 &&
                                        state == ActivityState.Done &&
                                        stateOf(date.minusDays(1)) == ActivityState.Done
                                val joinEnd =
                                    column < 6 &&
                                        dayNumber < shownMonth.lengthOfMonth() &&
                                        state == ActivityState.Done &&
                                        stateOf(date.plusDays(1)) == ActivityState.Done
                                DayCell(
                                    date = date,
                                    state = state,
                                    isToday = date == today,
                                    isSelected = date == selectedDate,
                                    joinStart = joinStart,
                                    joinEnd = joinEnd,
                                    onClick = { onSelect(date) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    state: ActivityState,
    isToday: Boolean,
    isSelected: Boolean,
    joinStart: Boolean,
    joinEnd: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val apple = Apple.colors
    val primary = MaterialTheme.colorScheme.primary
    val circle =
        when (state) {
            ActivityState.Done -> apple.orange
            ActivityState.Partial -> apple.orange.copy(alpha = 0.22f)
            ActivityState.Missed -> apple.red.copy(alpha = 0.16f)
            else -> Color.Transparent
        }
    val number =
        when {
            state == ActivityState.Done -> Color.White
            state == ActivityState.Partial -> apple.orange
            state == ActivityState.Missed -> apple.red
            isToday -> primary
            state == ActivityState.Future -> apple.tertiaryLabel
            state == ActivityState.Unscheduled -> apple.secondaryLabel
            else -> MaterialTheme.colorScheme.onSurface
        }
    val description =
        date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")) +
            (if (isToday) ", today" else "") +
            ": " +
            when (state) {
                ActivityState.Done -> "done"
                ActivityState.Partial -> "partly done"
                ActivityState.Missed -> "missed"
                ActivityState.Empty -> "no entry"
                ActivityState.Unscheduled -> "not scheduled"
                ActivityState.Future -> "upcoming"
            }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .height(48.dp)
                .semantics {
                    contentDescription = description
                    selected = isSelected
                }.clickable(enabled = state != ActivityState.Future, onClick = onClick),
    ) {
        // Streak bar behind the circle, reaching into the neighbouring cells.
        Row(modifier = Modifier.fillMaxWidth().height(36.dp)) {
            Box(Modifier.weight(1f).height(36.dp).background(if (joinStart) apple.orange else Color.Transparent))
            Box(Modifier.weight(1f).height(36.dp).background(if (joinEnd) apple.orange else Color.Transparent))
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(40.dp)
                    .then(
                        if (isSelected) {
                            // On an orange streak bar the accent ring would vanish, so it switches to the label color.
                            Modifier.border(
                                2.dp,
                                if (state ==
                                    ActivityState.Done
                                ) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    primary
                                },
                                CircleShape,
                            )
                        } else {
                            Modifier
                        },
                    ).padding(3.dp)
                    .clip(CircleShape)
                    .background(circle),
        ) {
            // Today, once done, carries the flame, as in a streak calendar.
            if (isToday && state == ActivityState.Done) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            } else {
                Text(
                    date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = number,
                    fontWeight = if (isToday || isSelected || state == ActivityState.Done) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}
