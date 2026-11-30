@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cibi.task.data.weekStart
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class ActivityState {
    Done,
    Missed,
    Empty,
    Unscheduled,
    Future,
}

@Composable
fun ActivityCalendar(
    today: LocalDate,
    selectedDate: LocalDate?,
    stateFor: (LocalDate) -> ActivityState,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentWeek = weekStart(today)
    var endWeekText by rememberSaveable { mutableStateOf(currentWeek.toString()) }
    val endWeek = LocalDate.parse(endWeekText)
    val firstDay = endWeek.minusWeeks(3)
    val lastDay = endWeek.plusDays(6)
    LaunchedEffect(selectedDate) {
        if (selectedDate != null && (selectedDate < firstDay || selectedDate > lastDay)) {
            endWeekText = weekStart(selectedDate).coerceAtMost(currentWeek).toString()
        }
    }
    val weekdays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val singleRowWeeks = maxWidth >= 384.dp
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = {
                    val previous = endWeek.minusWeeks(4)
                    endWeekText = previous.toString()
                    onSelect(previous.plusDays(6))
                }) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Previous four weeks",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    "${firstDay.format(DateTimeFormatter.ofPattern("d MMM"))} – ${lastDay.format(DateTimeFormatter.ofPattern("d MMM"))}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
                IconButton(
                    onClick = {
                        val next = (endWeek.plusWeeks(4)).coerceAtMost(currentWeek)
                        endWeekText = next.toString()
                        onSelect(minOf(next.plusDays(6), today))
                    },
                    enabled = endWeek < currentWeek,
                ) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next four weeks") }
            }
            if (singleRowWeeks) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    weekdays.forEach { day ->
                        Surface(modifier = Modifier.size(48.dp), color = Color.Transparent) {
                            androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                                Text(day.take(1), style = MaterialTheme.typography.labelSmall, color = Apple.colors.secondaryLabel)
                            }
                        }
                    }
                }
            }
            repeat(4) { week ->
                val weekdaysInRow = if (singleRowWeeks) 7 else 4
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(if (singleRowWeeks) 1 else 2) { segment ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(minOf(weekdaysInRow, 7 - segment * weekdaysInRow)) { index ->
                                val weekday = segment * weekdaysInRow + index
                                val date = firstDay.plusDays((week * 7 + weekday).toLong())
                                val state = if (date > today) ActivityState.Future else stateFor(date)
                                val colors = MaterialTheme.colorScheme
                                val apple = Apple.colors
                                val background =
                                    when (state) {
                                        ActivityState.Done -> apple.green
                                        ActivityState.Missed -> apple.red.copy(alpha = 0.16f)
                                        ActivityState.Empty -> apple.fill
                                        ActivityState.Unscheduled, ActivityState.Future -> Color.Transparent
                                    }
                                val foreground =
                                    when (state) {
                                        ActivityState.Done -> Color.White
                                        ActivityState.Missed -> apple.red
                                        ActivityState.Future -> apple.tertiaryLabel
                                        ActivityState.Unscheduled -> apple.secondaryLabel
                                        ActivityState.Empty -> colors.onSurface
                                    }
                                val description =
                                    "${date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}" +
                                        (if (date == today) ", today" else "") +
                                        ": ${state.name.lowercase()}" +
                                        (if (selectedDate == date) ", selected" else "")
                                Surface(
                                    modifier =
                                        Modifier
                                            .size(48.dp)
                                            .semantics {
                                                contentDescription = description
                                                selected = selectedDate == date
                                            }.clickable(enabled = date <= today) { onSelect(date) },
                                    shape = CircleShape,
                                    color = background,
                                    border =
                                        if (selectedDate ==
                                            date
                                        ) {
                                            BorderStroke(2.dp, if (date == today) colors.primary else colors.onSurface)
                                        } else {
                                            null
                                        },
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                        if (!singleRowWeeks) {
                                            Text(weekdays[weekday], style = MaterialTheme.typography.labelSmall, color = foreground)
                                        }
                                        Text(
                                            date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (date == today && state != ActivityState.Done) colors.primary else foreground,
                                            fontWeight = if (selectedDate == date || date == today) FontWeight.Bold else FontWeight.Normal,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
