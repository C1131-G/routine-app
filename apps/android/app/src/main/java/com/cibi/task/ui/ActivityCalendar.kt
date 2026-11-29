@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
    selected: LocalDate?,
    stateFor: (LocalDate) -> ActivityState,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstDay = weekStart(today).minusWeeks(3)
    val weekdays = listOf("M", "T", "W", "T", "F", "S", "S")
    Column(modifier = modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.widthIn(min = 336.dp)) {
            weekdays.forEach { day ->
                Surface(modifier = Modifier.size(48.dp), color = MaterialTheme.colorScheme.surface) {
                    androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                        Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        repeat(4) { week ->
            Row(modifier = Modifier.widthIn(min = 336.dp)) {
                repeat(7) { weekday ->
                    val date = firstDay.plusDays((week * 7 + weekday).toLong())
                    val state = if (date > today) ActivityState.Future else stateFor(date)
                    val colors = MaterialTheme.colorScheme
                    val background =
                        when (state) {
                            ActivityState.Done -> colors.primaryContainer
                            ActivityState.Missed -> colors.errorContainer
                            ActivityState.Empty -> colors.surfaceVariant
                            ActivityState.Unscheduled, ActivityState.Future -> colors.surface
                        }
                    val foreground =
                        when (state) {
                            ActivityState.Done -> colors.onPrimaryContainer
                            ActivityState.Missed -> colors.onErrorContainer
                            else -> colors.onSurfaceVariant
                        }
                    val description = "${date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}: ${state.name.lowercase()}"
                    Surface(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .semantics { contentDescription = description }
                                .clickable(enabled = date <= today) { onSelect(date) },
                        shape = MaterialTheme.shapes.small,
                        color = background,
                        border = if (selected == date) BorderStroke(2.dp, colors.primary) else null,
                    ) {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                date.dayOfMonth.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = foreground,
                                fontWeight = if (selected == date || date == today) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}
