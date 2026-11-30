@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.ReviewSchedule
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.WeeklyReviewRepository
import com.cibi.task.data.habitProgress
import com.cibi.task.data.isHabitScheduled
import com.cibi.task.data.weekStart
import com.cibi.task.data.weeklySummary
import com.cibi.task.data.writtenReason
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
    val through = minOf(end, today)
    val summary = weeklySummary(selectedWeek, tasks, habitList, checkins, dailyReviews, through = through)
    val daysSoFar = (ChronoUnit.DAYS.between(selectedWeek, through) + 1).toInt().coerceIn(1, 7)
    val review = savedWeeklyReviews.firstOrNull { it.weekStart == selectedWeek.toString() }
    var worked by rememberSaveable(selectedWeek, review?.id) { mutableStateOf(review?.worked.orEmpty()) }
    var adjust by rememberSaveable(selectedWeek, review?.id) { mutableStateOf(review?.adjust.orEmpty()) }
    var message by remember { mutableStateOf<String?>(null) }
    var selectedActivityDayText by rememberSaveable { mutableStateOf(today.toString()) }
    val selectedActivityDay = LocalDate.parse(selectedActivityDayText)
    val activeHabits = habitList.filter { it.archivedAt == null }
    // The calendar's own job: how each whole day went, across tasks and habits together.
    // Single-habit streaks already live in "Habit streaks" and on each habit's page.
    val summaryFor: (LocalDate) -> DaySummary = { date ->
        val day = date.toString()
        val dayTasks = tasks.filter { it.plannedDate == day }
        val dueHabits = activeHabits.filter { isHabitScheduled(it, date) }
        DaySummary(
            tasksDone = dayTasks.count { it.isDone },
            tasksTotal = dayTasks.size,
            habitsDone = dueHabits.count { habit -> checkins.any { it.habitId == habit.id && it.checkinDate == day && it.succeeded } },
            habitsTotal = dueHabits.size,
            reviewed = dailyReviews.any { it.reviewDate == day },
        )
    }
    val dayState: (LocalDate) -> ActivityState = { date ->
        val summary = summaryFor(date)
        when {
            summary.total == 0 -> ActivityState.Unscheduled
            summary.done == summary.total -> ActivityState.Done
            summary.done > 0 -> ActivityState.Partial
            date < today -> ActivityState.Missed
            else -> ActivityState.Empty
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
    val weekLabel =
        if (selectedWeek == currentWeek) {
            "This week"
        } else {
            "${selectedWeek.format(DateTimeFormatter.ofPattern("d MMM"))} – ${end.format(DateTimeFormatter.ofPattern("d MMM"))}"
        }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Progress", "What you showed up for, at a glance.")

        // Summary: Fitness-style rings for the selected week.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
            Text(weekLabel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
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
        val rings =
            listOf(
                Ring("Tasks", summary.completedTasks, summary.plannedTasks, MaterialTheme.colorScheme.primary),
                Ring("Habits", summary.successfulHabitCheckins, summary.scheduledHabitCheckins, Apple.colors.green),
                Ring("Reviews", summary.dailyReviews, daysSoFar, Apple.colors.orange),
            )
        InsetGroup {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            ) {
                ActivityRings(rings)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    rings.forEach { ring -> RingLegend(ring) }
                }
            }
        }

        if (activeHabits.isNotEmpty()) {
            SectionHeader("Habit streaks")
            InsetGroup {
                activeHabits.forEachIndexed { index, habit ->
                    if (index > 0) CellDivider()
                    val progress = remember(habit, checkins, today) { habitProgress(habit, checkins, today) }
                    CellRow(onClick = { onOpenHabit(habit.id) }) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(habit.title, style = MaterialTheme.typography.bodyLarge)
                            MiniBar(progress.fraction)
                            Text(
                                "${stageLabel(progress.stage, habit.kind == "quit")} · next goal ${progress.next}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Apple.colors.secondaryLabel,
                            )
                        }
                        StreakFlame(progress.streak, size = 26.dp, style = MaterialTheme.typography.headlineSmall)
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Apple.colors.tertiaryLabel,
                            modifier = Modifier.padding(start = 8.dp).size(20.dp),
                        )
                    }
                }
            }
            SectionFooter("Goals step up 1, 3, 5, 7, 14, 21, 30 and on. After a slip, the ladder starts small again.")
        }

        SectionHeader("Day by day")
        InsetGroup {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                ActivityCalendar(
                    today,
                    selectedActivityDay,
                    dayState,
                    onSelect = { selectedActivityDayText = it.toString() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val summary = summaryFor(selectedActivityDay)
            CellDivider()
            CellRow {
                Text(
                    selectedActivityDay.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    when (dayState(selectedActivityDay)) {
                        ActivityState.Done -> "Complete"
                        ActivityState.Partial -> "${summary.done} of ${summary.total}"
                        ActivityState.Missed -> "Missed"
                        ActivityState.Empty -> "Not started"
                        ActivityState.Unscheduled -> "Nothing planned"
                        ActivityState.Future -> "Upcoming"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Apple.colors.secondaryLabel,
                )
            }
            if (summary.tasksTotal > 0) {
                CellDivider()
                SummaryCell("Tasks", "${summary.tasksDone} of ${summary.tasksTotal}", summary.tasksDone == summary.tasksTotal)
            }
            if (summary.habitsTotal > 0) {
                CellDivider()
                SummaryCell("Habits", "${summary.habitsDone} of ${summary.habitsTotal}", summary.habitsDone == summary.habitsTotal)
            }
            if (summary.total > 0) {
                CellDivider()
                SummaryCell("Daily review", if (summary.reviewed) "Saved" else "Not yet", summary.reviewed)
            }
        }
        SectionFooter("Full days are orange and join into a run. Lighter days were partly done.")

        val reviewSchedule = ReviewSchedule.load(LocalContext.current)
        val weeklyOpen =
            selectedWeek < currentWeek ||
                review != null ||
                !reviewSchedule.weeklyOn ||
                reviewSchedule.weeklyOpen(selectedWeek, LocalDateTime.now())
        if (weeklyOpen) {
            SectionHeader("Weekly review", trailing = weekLabel)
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
                            }
                        },
                        enabled = worked.isNotBlank() || adjust.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (review == null) "Save weekly review" else "Update weekly review") }
                }
            }
        }
        if (message != null) SectionFooter(requireNotNull(message), color = Apple.colors.red)

        val unfinished = tasks.filter { it.plannedDate?.let(inWeek) == true && !it.isDone && it.writtenReason != null }
        if (unfinished.isNotEmpty()) {
            SectionHeader("What got in the way")
            InsetGroup {
                unfinished.forEachIndexed { index, task ->
                    if (index > 0) CellDivider()
                    NoteCell(task.title, task.writtenReason.orEmpty())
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
        BottomBarSpacer()
    }
    var conflictSnoozed by remember(review?.id) { mutableStateOf(false) }
    if (review?.conflict == true && !conflictSnoozed) {
        ConflictDialog(
            itemName = "Weekly review, $weekLabel",
            onKeepLocal = {
                conflictSnoozed = true
                resolve(true)
            },
            onUseCloud = {
                conflictSnoozed = true
                resolve(false)
            },
            onLater = { conflictSnoozed = true },
        )
    }
}

/** Everything planned for one day, for the whole-day calendar. */
private data class DaySummary(
    val tasksDone: Int,
    val tasksTotal: Int,
    val habitsDone: Int,
    val habitsTotal: Int,
    val reviewed: Boolean,
) {
    val done: Int get() = tasksDone + habitsDone
    val total: Int get() = tasksTotal + habitsTotal
}

@Composable
private fun SummaryCell(
    label: String,
    value: String,
    complete: Boolean,
) {
    CellRow {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (complete) FontWeight.SemiBold else FontWeight.Normal,
            color = if (complete) Apple.colors.orange else Apple.colors.secondaryLabel,
        )
    }
}

private data class Ring(
    val label: String,
    val value: Int,
    val total: Int,
    val color: Color,
) {
    val fraction: Float get() = if (total <= 0) 0f else (value.toFloat() / total).coerceIn(0f, 1f)
}

/** Three concentric rings, outer to inner, like the Fitness app's activity rings. */
@Composable
private fun ActivityRings(rings: List<Ring>) {
    // Rings fill outer to inner, a beat apart, the first time the page opens; later changes follow smoothly.
    val fractions = rings.mapIndexed { index, ring -> rememberFill(ring.fraction, delayMillis = 120L + index * 90L) }
    val description = rings.joinToString(", ") { "${it.label} ${it.value} of ${it.total}" }
    Canvas(modifier = Modifier.size(112.dp).clearAndSetSemantics { contentDescription = description }) {
        val stroke = 14.dp.toPx()
        val gap = 3.dp.toPx()
        rings.forEachIndexed { index, ring ->
            val inset = stroke / 2 + index * (stroke + gap)
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(ring.color.copy(alpha = 0.18f), -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            if (fractions[index] > 0f) {
                drawArc(
                    ring.color,
                    -90f,
                    360f * fractions[index],
                    false,
                    topLeft,
                    arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
    }
}

@Composable
private fun RingLegend(ring: Ring) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(ring.color))
        Text(ring.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp).weight(1f))
        AnimatedCount(ring.value, MaterialTheme.typography.bodyLarge, ring.color, fontWeight = FontWeight.SemiBold)
        Text("/${ring.total}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = ring.color)
    }
}

@Composable
private fun MiniBar(fraction: Float) {
    val animated = rememberFill(fraction, delayMillis = 200)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Apple.colors.fill),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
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
