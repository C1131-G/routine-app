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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
    val resolve: (Boolean) -> Unit = { keepLocal ->
        review?.let {
            scope.launch {
                try {
                    weeklyReviews.resolveWeeklyConflict(it, keepLocal)
                    message = null
                } catch (_: Exception) {
                    message = "Connect to resolve this review."
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Progress", "A clear view of what you showed up for.")

        SectionHeader("Streaks")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoicePill("Daily reviews", selected = selectedHabit == null, onClick = { selectedHabitId = null })
            activeHabits.forEach { habit ->
                ChoicePill(habit.title, selected = selectedHabit?.id == habit.id, onClick = { selectedHabitId = habit.id })
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            StatTile("Current", selectedStreak.current, Apple.colors.orange, Modifier.weight(1f))
            StatTile("Best", selectedStreak.best, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        InsetGroup {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                ActivityCalendar(
                    today,
                    selectedActivityDay,
                    activityState,
                    onSelect = { selectedActivityDayText = it.toString() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            CellDivider()
            CellRow {
                Text(
                    selectedActivityDay.format(DateTimeFormatter.ofPattern("EEE, d MMM")),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    activityLabel(activityState(selectedActivityDay), selectedHabit != null),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Apple.colors.secondaryLabel,
                )
            }
            if (selectedHabit != null) {
                CellDivider()
                ActionCell("Open ${selectedHabit.title}", { onOpenHabit(selectedHabit.id) })
            }
        }
        SectionFooter(
            if (selectedHabit == null) {
                "A day without a saved review breaks the streak. Today stays open until tomorrow."
            } else {
                "A missed or unrecorded scheduled day breaks the streak. Unscheduled days are skipped."
            },
        )

        SectionHeader("Weekly review")
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = {
                selectedWeekText = selectedWeek.minusWeeks(1).toString()
                message = null
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous week",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            CalendarPickerButton(
                date = selectedWeek,
                onDateSelected = {
                    selectedWeekText = weekStart(it).toString()
                    message = null
                },
                label = "${selectedWeek.format(
                    DateTimeFormatter.ofPattern("d MMM"),
                )} – ${end.format(DateTimeFormatter.ofPattern("d MMM"))}",
                maxDate = today,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    selectedWeekText = selectedWeek.plusWeeks(1).toString()
                    message = null
                },
                enabled = selectedWeek < currentWeek,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next week",
                    tint = if (selectedWeek < currentWeek) MaterialTheme.colorScheme.primary else Apple.colors.tertiaryLabel,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        InsetGroup {
            WeeklyMetric("Tasks", "${summary.completedTasks} of ${summary.plannedTasks} completed")
            CellDivider()
            WeeklyMetric("Habits", "${summary.successfulHabitCheckins} of ${summary.scheduledHabitCheckins} check-ins")
            CellDivider()
            WeeklyMetric("Daily reviews", "${summary.dailyReviews} saved")
        }
        Spacer(Modifier.height(16.dp))
        InsetGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppleTextField(
                    worked,
                    { worked = it.take(2000) },
                    label = { Text("What worked this week?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                AppleTextField(
                    adjust,
                    { adjust = it.take(2000) },
                    label = { Text("What will you adjust next week?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                PrimaryButton(
                    onClick = {
                        scope.launch {
                            weeklyReviews.saveWeeklyReview(ownerId, selectedWeek.toString(), worked, adjust)
                            message = "Weekly review saved on phone"
                        }
                    },
                    enabled = worked.isNotBlank() || adjust.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (review == null) "Save weekly review" else "Update weekly review") }
                if (review?.pending == true) StatusText("Saved on phone")
                if (review?.conflict == true) {
                    StatusText("Weekly review needs sync review", color = Apple.colors.red)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        TintedButton(onClick = { resolve(true) }, modifier = Modifier.weight(1f)) { Text("Keep mine") }
                        TintedButton(onClick = { resolve(false) }, modifier = Modifier.weight(1f)) { Text("Use cloud") }
                    }
                }
            }
        }
        if (message != null) SectionFooter(requireNotNull(message), color = Apple.colors.green)

        val unfinished = tasks.filter { it.plannedDate?.let(inWeek) == true && !it.isDone && !it.incompleteReason.isNullOrBlank() }
        if (unfinished.isNotEmpty()) {
            SectionHeader("What got in the way")
            InsetGroup {
                unfinished.forEachIndexed { index, task ->
                    if (index > 0) CellDivider()
                    NoteCell(task.title, task.incompleteReason.orEmpty())
                }
            }
        }
        val notes = dailyReviews.filter { inWeek(it.reviewDate) && it.note.isNotBlank() }
        if (notes.isNotEmpty()) {
            SectionHeader("Daily reflections")
            InsetGroup {
                notes.forEachIndexed { index, dayReview ->
                    if (index > 0) CellDivider()
                    NoteCell(
                        LocalDate.parse(dayReview.reviewDate).format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                        dayReview.note,
                    )
                }
            }
        }
        Spacer(Modifier.height(32.dp))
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

/** A Health-style stat: small label over a large rounded number with its unit. */
@Composable
private fun StatTile(
    label: String,
    days: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    InsetGroup(modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = tint)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(days.toString(), style = MaterialTheme.typography.headlineLarge)
                Text(
                    if (days == 1) " day" else " days",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Apple.colors.secondaryLabel,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun WeeklyMetric(
    label: String,
    value: String,
) {
    CellRow {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = Apple.colors.secondaryLabel)
    }
}

@Composable
private fun NoteCell(
    title: String,
    body: String,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
    }
}
