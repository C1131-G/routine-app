@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.R
import com.cibi.task.data.DailyReview
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.tasksReadyForReview
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val frequencies = listOf("once", "daily", "weekdays", "weekly")

@Composable
fun PlanningScreen(
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    message: String?,
    onAddTask: (String, String, String?, String) -> Unit,
    onEditTask: (TaskEntity, String, String, String?, String) -> Unit,
    onReviewDetail: (TaskEntity, String, String) -> Unit,
    onCompleteReview: (String, String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onSync: () -> Unit,
) {
    val allTasks by taskFlow.collectAsState(initial = emptyList())
    val reviewState by produceState<List<DailyReview>?>(initialValue = null, reviewFlow) {
        reviewFlow.collect { value = it }
    }
    val reviews = reviewState.orEmpty()
    val today by rememberLocalDate()
    var selectedDateText by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedDateText)
    var reviewMode by rememberSaveable { mutableStateOf(false) }
    var prompted by rememberSaveable { mutableStateOf(false) }
    var reviewNote by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    val tasks =
        allTasks
            .filter { it.plannedDate == selected.toString() }
            .sortedWith(compareBy<TaskEntity> { it.dueTime == null }.thenBy { it.dueTime }.thenBy { it.updatedAt })
    val reviewed = reviews.any { it.reviewDate == selected.toString() }
    val reviewReady = tasksReadyForReview(tasks)
    val markedCount = tasks.count { it.isDone || !it.incompleteReason.isNullOrBlank() }

    LaunchedEffect(reviewReady) {
        if (!reviewReady) reviewMode = false
    }

    LaunchedEffect(selected, reviewed) {
        reviewNote = reviews.firstOrNull { it.reviewDate == selected.toString() }?.note.orEmpty()
    }

    LaunchedEffect(allTasks, reviewState, today) {
        val yesterday = today.minusDays(1)
        if (reviewState != null &&
            !prompted &&
            allTasks.any { it.plannedDate == yesterday.toString() } &&
            reviews.none { it.reviewDate == yesterday.toString() }
        ) {
            selectedDateText = yesterday.toString()
            reviewMode = false
            prompted = true
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(R.drawable.ic_routine_mark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(28.dp),
            )
            Text(
                "Routine",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            if (selected != today) {
                TextButton(onClick = {
                    selectedDateText = today.toString()
                    reviewMode = false
                }) { Text("Today") }
            }
            TextButton(onClick = onSync) { Text("Sync") }
        }
        Text(
            if (selected == today) {
                "Today"
            } else if (selected == today.plusDays(1)) {
                "Tomorrow"
            } else {
                selected.toString()
            },
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = {
                selectedDateText = selected.minusDays(1).toString()
                reviewMode = false
            }) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous day") }
            CalendarPickerButton(
                date = selected,
                onDateSelected = {
                    selectedDateText = it.toString()
                    reviewMode = false
                },
                label = selected.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = {
                selectedDateText = selected.plusDays(1).toString()
                reviewMode = false
            }) { Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Next day") }
        }
        if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(24.dp))
        Text("Your plan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("${tasks.count { it.isDone }} of ${tasks.size} completed", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (tasks.isEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Nothing planned yet. Add the first thing you want to do.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        tasks.forEach { task ->
            TaskRow(task, onToggleTask, onReviewDetail, onResolveConflict, onEdit = { editing = task })
            HorizontalDivider()
        }
        Spacer(Modifier.height(20.dp))
        TaskEditor(
            key = "new-$selected",
            initialTitle = "",
            initialDate = selected.toString(),
            initialTime = null,
            initialFrequency = "once",
            submitLabel = "Add to plan",
            onSubmit = { title, day, time, frequency -> onAddTask(title, day, time, frequency) },
        )
        Spacer(Modifier.height(28.dp))
        if (selected <= today && reviewReady) {
            OutlinedButton(onClick = { reviewMode = !reviewMode }, modifier = Modifier.fillMaxWidth()) {
                Text(if (reviewed) "View daily review" else "Review this day")
            }
            if (reviewMode) {
                Spacer(Modifier.height(12.dp))
                Text("Evening review", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("${tasks.count { it.isDone }} done · ${tasks.count { !it.isDone }} not done")
                tasks.filterNot { it.isDone }.forEach { task ->
                    Spacer(Modifier.height(8.dp))
                    Text(task.title, fontWeight = FontWeight.Medium)
                    Text("Why: ${task.incompleteReason}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!task.reviewNote.isNullOrBlank()) Text(task.reviewNote, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = reviewNote,
                    onValueChange = { reviewNote = it.take(2000) },
                    label = { Text("What did you learn today? (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onCompleteReview(selected.toString(), reviewNote) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (reviewed) "Update review and tomorrow's plan" else "Finish review and plan tomorrow") }
                if (reviewed) Text("Review saved", color = MaterialTheme.colorScheme.primary)
            }
        } else if (selected <= today) {
            Text(
                if (tasks.isEmpty()) {
                    "Add a task to start this day's review."
                } else {
                    "Mark every task done or not done to unlock the review ($markedCount/${tasks.size})."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
    editing?.let { task ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit task") },
            text = {
                Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    TaskEditor(
                        key = task.id,
                        initialTitle = task.title,
                        initialDate = task.plannedDate ?: selected.toString(),
                        initialTime = task.dueTime,
                        initialFrequency = task.frequency,
                        submitLabel = "Save changes",
                        onSubmit = { title, day, time, frequency ->
                            onEditTask(task, title, day, time, frequency)
                            editing = null
                        },
                    )
                }
            },
            confirmButton = { TextButton(onClick = { editing = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: (TaskEntity) -> Unit,
    onMarkNotDone: (TaskEntity, String, String) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    var editingReason by remember(task.id) { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = task.isDone, onCheckedChange = { onToggle(task) })
            Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                Text(task.title, fontWeight = FontWeight.Medium)
                val detail = listOfNotNull(task.dueTime?.take(5), task.frequency.takeIf { it != "once" }).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (task.pending) {
                    Text(
                        "Saved on phone",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (task.conflict) {
                    Text("Needs sync review", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
            TextButton(onClick = onEdit) { Text("Edit") }
        }
        if (!task.isDone) {
            if (!task.incompleteReason.isNullOrBlank()) {
                Text("Not done: ${task.incompleteReason}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { editingReason = true }) {
                Text(if (task.incompleteReason.isNullOrBlank()) "Mark not done" else "Edit reason")
            }
        }
        if (task.conflict) {
            TextButton(onClick = { onResolveConflict(task, true) }, modifier = Modifier.fillMaxWidth()) { Text("Keep mine") }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { onResolveConflict(task, false) }, modifier = Modifier.fillMaxWidth()) { Text("Use cloud") }
        }
    }
    if (editingReason) {
        var reason by remember(task.id, task.incompleteReason) { mutableStateOf(task.incompleteReason.orEmpty()) }
        var note by remember(task.id, task.reviewNote) { mutableStateOf(task.reviewNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingReason = false },
            title = { Text("Mark not done") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(task.title)
                    OutlinedTextField(
                        reason,
                        { reason = it.take(240) },
                        label = { Text("Why wasn't this done?") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        note,
                        { note = it.take(2000) },
                        label = { Text("Note (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onMarkNotDone(task, reason, note)
                        editingReason = false
                    },
                    enabled = reason.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingReason = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun TaskEditor(
    key: String,
    initialTitle: String,
    initialDate: String,
    initialTime: String?,
    initialFrequency: String,
    submitLabel: String,
    onSubmit: (String, String, String?, String) -> Unit,
) {
    var title by remember(key) { mutableStateOf(initialTitle) }
    var date by remember(key) { mutableStateOf(LocalDate.parse(initialDate)) }
    var time by remember(key) { mutableStateOf(initialTime?.let { LocalTime.parse(it.take(5)) }) }
    var frequency by remember(key) { mutableStateOf(initialFrequency) }
    Column {
        OutlinedTextField(title, { title = it.take(240) }, label = { Text("Task") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        var optionsExpanded by remember(key) { mutableStateOf(initialTitle.isNotBlank()) }
        TextButton(onClick = { optionsExpanded = !optionsExpanded }) {
            Text(if (optionsExpanded) "Fewer options" else "Date, time and repeat")
        }
        if (optionsExpanded) {
            Spacer(Modifier.height(8.dp))
            Text("Date", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            CalendarPickerButton(date = date, onDateSelected = { date = it }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            Text("Time (optional)", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            ClockPickerButton(time = time, onTimeSelected = { time = it }, modifier = Modifier.fillMaxWidth())
            if (time != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { time = null }, modifier = Modifier.fillMaxWidth()) { Text("Clear time") }
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                frequencies.forEach { choice ->
                    FilterChip(
                        selected = frequency == choice,
                        onClick = { frequency = choice },
                        label = { Text(choice) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                onSubmit(title.trim(), date.toString(), time?.toString(), frequency)
                title = ""
                if (initialTitle.isBlank()) {
                    date = LocalDate.parse(initialDate)
                    time = null
                    frequency = "once"
                    optionsExpanded = false
                }
            },
            enabled = title.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(submitLabel) }
    }
}
