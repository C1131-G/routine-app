@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.WeeklyReviewRepository
import com.cibi.task.data.dailyStreak
import com.cibi.task.data.habitStreak
import com.cibi.task.data.isHabitScheduled
import com.cibi.task.data.weekStart
import com.cibi.task.data.weeklySummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ProgressScreen(
    ownerId: String,
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    habits: HabitRepository,
    weeklyReviews: WeeklyReviewRepository,
    onOpenHabit: (String) -> Unit,
) {
    val habitFlow = remember(ownerId, habits) { habits.observeHabits(ownerId) }
    val checkinFlow = remember(ownerId, habits) { habits.observeCheckins(ownerId) }
    val weeklyFlow = remember(ownerId, weeklyReviews) { weeklyReviews.observeWeeklyReviews(ownerId) }
    val tasks by taskFlow.collectAsState(initial = emptyList())
    val dailyReviews by reviewFlow.collectAsState(initial = emptyList())
    val habitList by habitFlow.collectAsState(initial = emptyList())
    val checkins by checkinFlow.collectAsState(initial = emptyList())
    val savedWeeklyReviews by weeklyFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val today by rememberLocalDate()
    val currentWeek = weekStart(today)
    var selectedWeekText by rememberSaveable { mutableStateOf(currentWeek.toString()) }
    val selectedWeek = LocalDate.parse(selectedWeekText)
    val end = selectedWeek.plusDays(6)
    val summary =
        weeklySummary(
            selectedWeek,
            tasks,
            habitList,
            checkins,
            dailyReviews,
            through = minOf(end, today),
        )
    val review = savedWeeklyReviews.firstOrNull { it.weekStart == selectedWeek.toString() }
    var worked by rememberSaveable(selectedWeek, review?.id) { mutableStateOf(review?.worked.orEmpty()) }
    var adjust by rememberSaveable(selectedWeek, review?.id) { mutableStateOf(review?.adjust.orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }
    val reviewStreak = dailyStreak(dailyReviews.map { LocalDate.parse(it.reviewDate) }.toSet(), today)
    var selectedHabitId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedActivityDayText by rememberSaveable { mutableStateOf(today.toString()) }
    val selectedActivityDay = LocalDate.parse(selectedActivityDayText)
    val activeHabits = habitList.filter { it.archivedAt == null }
    val selectedHabit = activeHabits.firstOrNull { it.id == selectedHabitId }
    val selectedStreak = selectedHabit?.let { habitStreak(it, checkins, today) } ?: reviewStreak
    val activityState: (LocalDate) -> ActivityState = { date ->
        if (selectedHabit == null) {
            if (dailyReviews.any { it.reviewDate == date.toString() }) ActivityState.Done else ActivityState.Empty
        } else {
            val entry = checkins.firstOrNull { it.habitId == selectedHabit.id && it.checkinDate == date.toString() }
            when {
                entry?.succeeded == true -> ActivityState.Done
                entry?.succeeded == false -> ActivityState.Missed
                !isHabitScheduled(selectedHabit, date) -> ActivityState.Unscheduled
                else -> ActivityState.Empty
            }
        }
    }
    val inWeek: (String) -> Boolean = { date -> LocalDate.parse(date) in selectedWeek..end }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Text("Progress", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text("A clear view of what you showed up for.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            Text("Streaks", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = selectedHabit == null,
                    onClick = { selectedHabitId = null },
                    label = { Text("Daily reviews") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                activeHabits.forEach { habit ->
                    FilterChip(
                        selected = selectedHabit?.id == habit.id,
                        onClick = { selectedHabitId = habit.id },
                        label = { Text(habit.title) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "${selectedStreak.current} current · ${selectedStreak.best} best",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
        }
        ActivityCalendar(
            today,
            selectedActivityDay,
            activityState,
            onSelect = { selectedActivityDayText = it.toString() },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            val selectedState = activityState(selectedActivityDay)
            Text(
                "${selectedActivityDay.format(
                    DateTimeFormatter.ofPattern("EEE, d MMM"),
                )} · ${activityLabel(selectedState, selectedHabit != null)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selectedHabit != null) {
                TextButton(onClick = { onOpenHabit(selectedHabit.id) }) { Text("Open ${selectedHabit.title}") }
            }
            Text(
                if (selectedHabit == null) {
                    "A day without a saved review breaks the streak. Today stays open until tomorrow."
                } else {
                    "A missed or unrecorded scheduled day breaks the streak. Unscheduled days are skipped."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text("Weekly review", style = MaterialTheme.typography.titleLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CalendarPickerButton(
                    date = selectedWeek,
                    onDateSelected = {
                        selectedWeekText = weekStart(it).toString()
                        message = null
                    },
                    label = selectedWeek.format(DateTimeFormatter.ofPattern("d MMM")),
                    maxDate = today,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            selectedWeekText = selectedWeek.minusWeeks(1).toString()
                            message = null
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Previous") }
                    OutlinedButton(
                        onClick = {
                            selectedWeekText = selectedWeek.plusWeeks(1).toString()
                            message = null
                        },
                        enabled = selectedWeek < currentWeek,
                        modifier = Modifier.weight(1f),
                    ) { Text("Next") }
                }
            }
            Text("$selectedWeek to $end", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            WeeklyMetric("Tasks", "${summary.completedTasks} of ${summary.plannedTasks} completed")
            WeeklyMetric("Habits", "${summary.successfulHabitCheckins} of ${summary.scheduledHabitCheckins} scheduled check-ins")
            WeeklyMetric("Daily reviews", "${summary.dailyReviews} saved")
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                worked,
                { worked = it.take(2000) },
                label = { Text("What worked this week?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            OutlinedTextField(
                adjust,
                { adjust = it.take(2000) },
                label = { Text("What will you adjust next week?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    scope.launch {
                        weeklyReviews.saveWeeklyReview(ownerId, selectedWeek.toString(), worked, adjust)
                        message = "Weekly review saved on phone"
                    }
                },
                enabled = worked.isNotBlank() || adjust.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (review == null) "Save weekly review" else "Update weekly review") }
            if (message != null) Text(requireNotNull(message), color = MaterialTheme.colorScheme.primary)
            if (review?.pending == true) Text("Saved on phone", style = MaterialTheme.typography.labelSmall)
            if (review?.conflict == true) {
                Text("Weekly review needs sync review", color = MaterialTheme.colorScheme.error)
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                weeklyReviews.resolveWeeklyConflict(review, true)
                                message = null
                            } catch (
                                _: Exception,
                            ) {
                                message = "Connect to resolve this review."
                            }
                        }
                    }) { Text("Keep mine") }
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                weeklyReviews.resolveWeeklyConflict(review, false)
                                message = null
                            } catch (
                                _: Exception,
                            ) {
                                message = "Connect to resolve this review."
                            }
                        }
                    }) { Text("Use cloud") }
                }
            }
            val unfinished = tasks.filter { it.plannedDate?.let(inWeek) == true && !it.isDone && !it.incompleteReason.isNullOrBlank() }
            if (unfinished.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("What got in the way", style = MaterialTheme.typography.titleMedium)
                unfinished.forEach { task -> Text("${task.title}: ${task.incompleteReason}") }
            }
            val notes = dailyReviews.filter { inWeek(it.reviewDate) && it.note.isNotBlank() }
            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("Daily reflections", style = MaterialTheme.typography.titleMedium)
                notes.forEach { dayReview -> Text("${dayReview.reviewDate}: ${dayReview.note}") }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun activityLabel(
    state: ActivityState,
    habitSelected: Boolean,
): String =
    when (state) {
        ActivityState.Done -> if (habitSelected) "Completed" else "Reviewed"
        ActivityState.Missed -> "Missed"
        ActivityState.Empty -> "No entry"
        ActivityState.Unscheduled -> "Not scheduled"
        ActivityState.Future -> "Upcoming"
    }

@Composable
private fun WeeklyMetric(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary)
    }
}
