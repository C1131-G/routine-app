@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.NOT_DONE_WITHOUT_REASON
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.dayBit
import com.cibi.task.data.isMarkedNotDone
import com.cibi.task.data.repeatLabel
import com.cibi.task.data.tasksReadyForReview
import com.cibi.task.data.weeklyDaysMask
import com.cibi.task.data.weeklyFrequency
import com.cibi.task.data.writtenReason
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val frequencies = listOf("once" to "Once", "daily" to "Daily", "weekdays" to "Weekdays", "weekly" to "Weekly")
private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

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
    onDeleteTask: (TaskEntity) -> Unit,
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
    var adding by rememberSaveable { mutableStateOf(false) }
    val tasksFor: (LocalDate) -> List<TaskEntity> = { day ->
        allTasks
            .filter { it.plannedDate == day.toString() }
            .sortedWith(compareBy<TaskEntity> { it.dueTime == null }.thenBy { it.dueTime }.thenBy { it.updatedAt })
    }
    val tasks = tasksFor(selected)
    val reviewed = reviews.any { it.reviewDate == selected.toString() }
    val reviewReady = tasksReadyForReview(tasks)
    val markedCount = tasks.count { it.isDone || it.isMarkedNotDone }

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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter),
    ) {
        Spacer(Modifier.height(12.dp))
        // Toolbar: actions sit top-right, as in an iOS navigation bar.
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1f))
            if (selected != today) {
                TextButton(onClick = {
                    selectedDateText = today.toString()
                    reviewMode = false
                }) { Text("Today", fontWeight = FontWeight.Normal) }
            }
            TextButton(onClick = onSync) { Text("Sync", fontWeight = FontWeight.Normal) }
            IconButton(onClick = { adding = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New task", tint = MaterialTheme.colorScheme.primary)
            }
        }
        LargeTitle(
            if (selected == today) {
                "Today"
            } else if (selected == today.plusDays(1)) {
                "Tomorrow"
            } else {
                selected.format(DateTimeFormatter.ofPattern("d MMMM"))
            },
            selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = {
                selectedDateText = selected.minusDays(1).toString()
                reviewMode = false
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous day",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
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
            }) {
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next day",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.red, modifier = Modifier.padding(top = 8.dp))
        }

        SectionHeader("Your plan", trailing = "${tasks.count { it.isDone }} of ${tasks.size} completed")
        // Moving to another day slides the list the way the date moved.
        AnimatedContent(
            targetState = selected,
            transitionSpec = { slideAlong(forward = targetState > initialState) },
            label = "planDay",
        ) { day ->
            val dayTasks = tasksFor(day)
            InsetGroup(Modifier.animateContentSize(Apple.settle())) {
                if (dayTasks.isEmpty()) {
                    CellRow {
                        Text(
                            "Nothing planned yet. Tap + to add the first thing you want to do.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                    }
                }
                dayTasks.forEachIndexed { index, task ->
                    key(task.id) {
                        if (index > 0) CellDivider(start = 60.dp)
                        TaskRow(task, onToggleTask, onReviewDetail, onResolveConflict, onEdit = { editing = task })
                    }
                }
            }
        }
        if (tasks.isNotEmpty()) {
            SectionFooter("Tap the circle for done or the cross for not done. Tap a task to edit it.")
        }

        Spacer(Modifier.height(28.dp))
        if (selected <= today && reviewReady) {
            TintedButton(onClick = { reviewMode = !reviewMode }, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                Text(if (reviewed) "View daily review" else "Review this day")
            }
            Reveal(reviewMode) {
                Column {
                    SectionHeader(
                        "Evening review",
                        trailing = "${tasks.count { it.isDone }} done · ${tasks.count { !it.isDone }} not done",
                    )
                    InsetGroup {
                        tasks.filterNot { it.isDone }.forEachIndexed { index, task ->
                            if (index > 0) CellDivider()
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(task.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                task.writtenReason?.let {
                                    Text("Why: $it", style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                                }
                                if (!task.reviewNote.isNullOrBlank()) {
                                    Text(task.reviewNote, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                                }
                            }
                        }
                        if (tasks.any { !it.isDone }) CellDivider()
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AppleTextField(
                                value = reviewNote,
                                onValueChange = { reviewNote = it.take(2000) },
                                label = { Text("What did you learn today? (optional)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                            )
                            PrimaryButton(
                                onClick = { onCompleteReview(selected.toString(), reviewNote) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(if (reviewed) "Update review and tomorrow's plan" else "Finish review and plan tomorrow") }
                        }
                    }
                    if (reviewed) SectionFooter("Review saved", color = Apple.colors.green)
                }
            }
        } else if (selected <= today) {
            Text(
                if (tasks.isEmpty()) {
                    "Add a task to start this day's review."
                } else {
                    "Mark every task done or not done to unlock the review ($markedCount/${tasks.size})."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Apple.colors.secondaryLabel,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Spacer(Modifier.height(32.dp))
    }
    editing?.let { task ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Edit task", style = MaterialTheme.typography.titleMedium) },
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
            confirmButton = { TextButton(onClick = { editing = null }) { Text("Close", fontWeight = FontWeight.Normal) } },
            dismissButton = {
                TextButton(onClick = {
                    onDeleteTask(task)
                    editing = null
                }) {
                    Text(
                        if (task.frequency == "once") "Delete task" else "Delete and stop repeating",
                        fontWeight = FontWeight.Normal,
                        color = Apple.colors.red,
                    )
                }
            },
        )
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("New task", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    TaskEditor(
                        key = "new-$selected",
                        initialTitle = "",
                        initialDate = selected.toString(),
                        initialTime = null,
                        initialFrequency = "once",
                        submitLabel = "Add to plan",
                        onSubmit = { title, day, time, frequency ->
                            onAddTask(title, day, time, frequency)
                            adding = false
                        },
                    )
                }
            },
            confirmButton = { TextButton(onClick = { adding = false }) { Text("Cancel", fontWeight = FontWeight.Normal) } },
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
    val notDone = task.isMarkedNotDone
    val titleColor by animateColorAsState(
        if (task.isDone || notDone) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
        Apple.settle(),
        label = "taskTitle",
    )
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            // One tap each: the leading circle marks done, the trailing cross marks not done.
            CompletionCircle(
                checked = task.isDone,
                onCheckedChange = { onToggle(task) },
                tint = Apple.colors.green,
                modifier = Modifier.semantics { contentDescription = "Mark done" },
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = "Edit", onClick = onEdit)
                        .padding(start = 4.dp, end = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                )
                val detail =
                    listOfNotNull(
                        task.dueTime?.take(5),
                        repeatLabel(task.frequency, task.plannedDate?.let(LocalDate::parse) ?: LocalDate.now()),
                    ).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel)
                }
                if (task.pending) StatusText("Saved on phone")
                if (task.conflict) StatusText("Needs sync review", color = Apple.colors.red)
            }
            CompletionCircle(
                checked = notDone,
                onCheckedChange = { mark ->
                    if (mark) {
                        onMarkNotDone(task, task.writtenReason ?: NOT_DONE_WITHOUT_REASON, task.reviewNote.orEmpty())
                    } else {
                        // A blank reason clears the mark.
                        onMarkNotDone(task, "", "")
                    }
                },
                tint = Apple.colors.red,
                mark = Icons.Rounded.Close,
                modifier = Modifier.semantics { contentDescription = "Mark not done" },
            )
        }
        Reveal(notDone) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 56.dp, end = 8.dp),
            ) {
                Text(
                    task.writtenReason?.let { "Not done: $it" } ?: "Not done",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apple.colors.orange,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { editingReason = true }) {
                    Text(
                        if (task.writtenReason == null) "Add reason" else "Edit reason",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
        }
        Reveal(task.conflict) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 52.dp, end = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TintedButton(onClick = { onResolveConflict(task, true) }, modifier = Modifier.weight(1f)) { Text("Keep mine") }
                TintedButton(onClick = { onResolveConflict(task, false) }, modifier = Modifier.weight(1f)) { Text("Use cloud") }
            }
        }
    }
    if (editingReason) {
        var reason by remember(task.id, task.incompleteReason) { mutableStateOf(task.writtenReason.orEmpty()) }
        var note by remember(task.id, task.reviewNote) { mutableStateOf(task.reviewNote.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingReason = false },
            title = { Text("Add a reason", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(task.title, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                    AppleTextField(
                        reason,
                        { reason = it.take(240) },
                        label = { Text("Why wasn't this done?") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppleTextField(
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
                        onMarkNotDone(task, reason.ifBlank { NOT_DONE_WITHOUT_REASON }, note)
                        editingReason = false
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingReason = false }) { Text("Cancel", fontWeight = FontWeight.Normal) } },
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
    var frequency by remember(key) { mutableStateOf(if (initialFrequency.startsWith("days:")) "weekly" else initialFrequency) }
    var weekMask by remember(key) {
        mutableIntStateOf(weeklyDaysMask(initialFrequency, LocalDate.parse(initialDate)) ?: dayBit(LocalDate.parse(initialDate)))
    }
    val chosenFrequency = if (frequency == "weekly") weeklyFrequency(weekMask, date) else frequency
    Column {
        AppleTextField(title, { title = it.take(240) }, label = { Text("Task") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(8.dp))
        var optionsExpanded by remember(key) { mutableStateOf(initialTitle.isNotBlank()) }
        TextButton(onClick = { optionsExpanded = !optionsExpanded }) {
            Text(if (optionsExpanded) "Fewer options" else "Date, time and repeat", fontWeight = FontWeight.Normal)
        }
        Reveal(optionsExpanded) {
            Column {
                Spacer(Modifier.height(8.dp))
                FieldLabel("Date")
                CalendarPickerButton(date = date, onDateSelected = { date = it }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                FieldLabel("Time (optional)")
                ClockPickerButton(time = time, onTimeSelected = { time = it }, modifier = Modifier.fillMaxWidth())
                Reveal(time != null) {
                    Column {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { time = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("Clear time", fontWeight = FontWeight.Normal, color = Apple.colors.red)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                FieldLabel("Repeat")
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    frequencies.forEach { (choice, label) ->
                        ChoicePill(text = label, selected = frequency == choice, onClick = { frequency = choice })
                    }
                }
                Reveal(frequency == "weekly") {
                    Column {
                        Spacer(Modifier.height(16.dp))
                        FieldLabel("Repeat on")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            weekdayNames.forEachIndexed { index, day ->
                                val bit = 1 shl index
                                ChoicePill(text = day, selected = weekMask and bit != 0, onClick = { weekMask = weekMask xor bit })
                            }
                        }
                        Text(
                            when (val count = Integer.bitCount(weekMask)) {
                                0 -> "Choose at least one day."
                                1 -> "Once a week"
                                7 -> "Every day"
                                else -> "$count times a week"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (weekMask == 0) Apple.colors.red else Apple.colors.secondaryLabel,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            onClick = {
                onSubmit(title.trim(), date.toString(), time?.toString(), chosenFrequency)
                title = ""
                if (initialTitle.isBlank()) {
                    date = LocalDate.parse(initialDate)
                    time = null
                    frequency = "once"
                    weekMask = dayBit(LocalDate.parse(initialDate))
                    optionsExpanded = false
                }
            },
            enabled = title.isNotBlank() && (frequency != "weekly" || weekMask != 0),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(submitLabel) }
    }
}

@Composable
fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = Apple.colors.secondaryLabel,
        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
    )
}
