@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.ReadingRepository
import com.cibi.task.data.Streak
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.dailyStreak
import com.cibi.task.data.habitStreak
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
    reading: ReadingRepository,
) {
    val habitFlow = remember(ownerId, habits) { habits.observeHabits(ownerId) }
    val checkinFlow = remember(ownerId, habits) { habits.observeCheckins(ownerId) }
    val bookFlow = remember(ownerId, reading) { reading.observeBooks(ownerId) }
    val entryFlow = remember(ownerId, reading) { reading.observeEntries(ownerId) }
    val weeklyFlow = remember(ownerId, reading) { reading.observeWeeklyReviews(ownerId) }
    val tasks by taskFlow.collectAsState(initial = emptyList())
    val dailyReviews by reviewFlow.collectAsState(initial = emptyList())
    val habitList by habitFlow.collectAsState(initial = emptyList())
    val checkins by checkinFlow.collectAsState(initial = emptyList())
    val books by bookFlow.collectAsState(initial = emptyList())
    val entries by entryFlow.collectAsState(initial = emptyList())
    val weeklyReviews by weeklyFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val today by rememberLocalDate()
    val currentWeek = weekStart(today)
    var selectedWeek by remember { mutableStateOf(currentWeek) }
    val end = selectedWeek.plusDays(6)
    val summary =
        weeklySummary(
            selectedWeek,
            tasks,
            habitList,
            checkins,
            entries,
            dailyReviews,
            through = minOf(end, today),
        )
    val review = weeklyReviews.firstOrNull { it.weekStart == selectedWeek.toString() }
    var worked by remember(selectedWeek, review?.id) { mutableStateOf(review?.worked.orEmpty()) }
    var adjust by remember(selectedWeek, review?.id) { mutableStateOf(review?.adjust.orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }
    val readingStreak = dailyStreak(entries.map { LocalDate.parse(it.entryDate) }.toSet(), today)
    val reviewStreak = dailyStreak(dailyReviews.map { LocalDate.parse(it.reviewDate) }.toSet(), today)
    val inWeek: (String) -> Boolean = { date -> LocalDate.parse(date) in selectedWeek..end }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Text("Progress", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        Text("A clear view of what you showed up for.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(22.dp))
        Text("Streaks", style = MaterialTheme.typography.titleLarge)
        StreakLine("Reading", readingStreak, "days")
        StreakLine("Daily reviews", reviewStreak, "days")
        habitList.filter { it.archivedAt == null }.forEach { habit ->
            StreakLine(habit.title, habitStreak(habit, checkins, today), "check-ins")
        }
        Text(
            "Only recorded days count. An unchecked day is never treated as success.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(18.dp))
        Text("Weekly review", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = {
                selectedWeek = selectedWeek.minusWeeks(1)
                message = null
            }) { Text("Previous") }
            CalendarPickerButton(
                date = selectedWeek,
                onDateSelected = {
                    selectedWeek = weekStart(it)
                    message = null
                },
                label = selectedWeek.format(DateTimeFormatter.ofPattern("d MMM")),
                maxDate = today,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = {
                    selectedWeek = selectedWeek.plusWeeks(1)
                    message = null
                },
                enabled = selectedWeek < currentWeek,
            ) { Text("Next") }
        }
        Text("$selectedWeek to $end", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        WeeklyMetric("Tasks", "${summary.completedTasks} of ${summary.plannedTasks} completed")
        WeeklyMetric("Habits", "${summary.successfulHabitCheckins} of ${summary.scheduledHabitCheckins} scheduled check-ins")
        WeeklyMetric("Reading", "${summary.pagesRead} pages across ${summary.readingDays} days")
        WeeklyMetric("Daily reviews", "${summary.dailyReviews} saved")
        Spacer(Modifier.height(18.dp))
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
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                scope.launch {
                    reading.saveWeeklyReview(ownerId, selectedWeek.toString(), worked, adjust)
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
                            reading.resolveWeeklyConflict(review, true)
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
                            reading.resolveWeeklyConflict(review, false)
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
        val takeaways = entries.filter { inWeek(it.entryDate) && it.learned.isNotBlank() }
        if (takeaways.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text("Reading takeaways", style = MaterialTheme.typography.titleMedium)
            takeaways.sortedBy { it.entryDate }.forEach { entry ->
                val title = books.firstOrNull { it.id == entry.bookId }?.title ?: "Book"
                Text("${entry.entryDate} · $title: ${entry.learned}")
            }
        }
        val unfinished = tasks.filter { it.plannedDate?.let(inWeek) == true && !it.isDone && !it.incompleteReason.isNullOrBlank() }
        if (unfinished.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text("What got in the way", style = MaterialTheme.typography.titleMedium)
            unfinished.forEach { task -> Text("${task.title}: ${task.incompleteReason}") }
        }
        val notes = dailyReviews.filter { inWeek(it.reviewDate) && it.note.isNotBlank() }
        if (notes.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text("Daily reflections", style = MaterialTheme.typography.titleMedium)
            notes.forEach { dayReview -> Text("${dayReview.reviewDate}: ${dayReview.note}") }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun StreakLine(
    title: String,
    streak: Streak,
    unit: String,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
        Text("${streak.current} now · ${streak.best} best $unit", color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun WeeklyMetric(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        Text(value, color = MaterialTheme.colorScheme.primary)
    }
}
