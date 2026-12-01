@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.NOT_DONE_WITHOUT_REASON
import com.cibi.task.data.ReviewSchedule
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.TaskStep
import com.cibi.task.data.categoryOrPersonal
import com.cibi.task.data.isMarkedNotDone
import com.cibi.task.data.repeatLabel
import com.cibi.task.data.stepList
import com.cibi.task.data.tasksReadyForReview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun PlanningScreen(
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    message: String?,
    onAddTask: (String, String, String?, String, String, List<TaskStep>) -> Unit,
    onEditTask: (TaskEntity, String, String, String?, String, String, List<TaskStep>) -> Unit,
    onStepsChange: (TaskEntity, List<TaskStep>) -> Unit,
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
    var openSteps by rememberSaveable { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("personal") }
    // Sync runs on its own; it only needs a person for a real conflict, shown as a popup.
    var snoozedConflicts by remember { mutableStateOf(setOf<String>()) }
    val tasksFor: (LocalDate) -> List<TaskEntity> = { day ->
        allTasks
            .filter { it.plannedDate == day.toString() }
            .sortedWith(compareBy<TaskEntity> { it.dueTime == null }.thenBy { it.dueTime }.thenBy { it.updatedAt })
    }
    val tasks = tasksFor(selected)
    val reviewed = reviews.any { it.reviewDate == selected.toString() }
    val reviewReady = tasksReadyForReview(tasks)
    val markedCount = tasks.count { it.isDone || it.isMarkedNotDone }
    // The review nudge waits for the chosen time (Settings > Reviews); earlier days are always open.
    val reviewSchedule = ReviewSchedule.load(LocalContext.current)
    val reviewTime = reviewSchedule.dailyOn && reviewSchedule.dailyOpen(selected, LocalDateTime.now())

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
            if (selected == today) {
                "${greeting(LocalTime.now())} · ${selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))}"
            } else {
                selected.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
            },
        )
        Spacer(Modifier.height(16.dp))
        WeekStrip(
            selected = selected,
            today = today,
            progressFor = { day ->
                tasksFor(day).takeIf { it.isNotEmpty() }?.let { dayTasks ->
                    DayProgress(dayTasks.count { it.isDone }, dayTasks.count { it.isMarkedNotDone }, dayTasks.size)
                }
            },
            onSelect = {
                selectedDateText = it.toString()
                reviewMode = false
            },
        )
        if (tasks.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            DayProgressCard(
                DayProgress(tasks.count { it.isDone }, tasks.count { it.isMarkedNotDone }, tasks.size),
                isToday = selected == today,
            )
        }
        if (message != null) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.red, modifier = Modifier.padding(top = 8.dp))
        }

        SectionHeader("Your plan")
        if (tasks.isNotEmpty()) {
            SegmentedControl(
                options = listOf("Personal", "Work"),
                selectedIndex = if (filter == "work") 1 else 0,
                onSelect = { filter = if (it == 1) "work" else "personal" },
            )
            Spacer(Modifier.height(10.dp))
        }
        // Moving to another day slides the list the way the date moved.
        AnimatedContent(
            targetState = selected,
            transitionSpec = { slideAlong(forward = targetState > initialState) },
            label = "planDay",
        ) { day ->
            val dayTasks = tasksFor(day).filter { it.categoryOrPersonal == filter }
            InsetGroup(Modifier.animateContentSize(Apple.settle())) {
                if (dayTasks.isEmpty()) {
                    CellRow {
                        Text(
                            "Nothing ${if (filter == "work") "for work" else "personal"} planned yet. Tap + to add one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                    }
                }
                dayTasks.forEachIndexed { index, task ->
                    key(task.id) {
                        if (index > 0) CellDivider(start = 60.dp)
                        TaskRow(task, onToggleTask, onReviewDetail, onOpen = { openSteps = task.id }, onEdit = { editing = task })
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
                            Text(
                                task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            )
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
        } else if (selected <= today && tasks.isNotEmpty() && reviewTime) {
            InsetGroup {
                CellRow {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Time to review your day", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Mark the ${tasks.size - markedCount} open " +
                                (if (tasks.size - markedCount == 1) "task" else "tasks") +
                                " done or not done to finish.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                    }
                }
            }
        }
        BottomBarSpacer()
    }
    allTasks.firstOrNull { it.id == openSteps }?.let { task ->
        TaskStepsDialog(
            task = task,
            onChange = { steps -> onStepsChange(task, steps) },
            onEdit = {
                openSteps = null
                editing = task
            },
            onDismiss = { openSteps = null },
        )
    }
    editing?.let { task ->
        EditTaskSheet(
            task = task,
            today = today,
            onDismiss = { editing = null },
            onSave = { title, day, time, frequency, category, steps ->
                onEditTask(task, title, day, time, frequency, category, steps)
                editing = null
            },
            onDelete = {
                onDeleteTask(task)
                editing = null
            },
        )
    }
    tasks.firstOrNull { it.conflict && it.id !in snoozedConflicts }?.let { task ->
        ConflictDialog(
            itemName = task.title,
            onKeepLocal = {
                snoozedConflicts = snoozedConflicts + task.id
                onResolveConflict(task, true)
            },
            onUseCloud = {
                snoozedConflicts = snoozedConflicts + task.id
                onResolveConflict(task, false)
            },
            onLater = { snoozedConflicts = snoozedConflicts + task.id },
        )
    }
    if (adding) {
        NewTaskSheet(
            day = selected,
            today = today,
            category = filter,
            onDismiss = { adding = false },
            onAdd = { title, day, time, frequency, category, steps ->
                onAddTask(title, day, time, frequency, category, steps)
                adding = false
            },
        )
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: (TaskEntity) -> Unit,
    onMarkNotDone: (TaskEntity, String, String) -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val notDone = task.isMarkedNotDone
    val steps = task.stepList()
    val titleColor by animateColorAsState(
        if (task.isDone || notDone) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
        Apple.settle(),
        label = "taskTitle",
    )
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp)) {
            // Left: done (green tick). Right: not done (cross). Each side has one meaning.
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
                        // Tap shows the steps; a long press opens the full editor.
                        .combinedClickable(
                            onClickLabel = "Open steps",
                            onLongClickLabel = "Edit",
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEdit()
                            },
                            onClick = onOpen,
                        ).padding(start = 4.dp, end = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor,
                )
                val detail =
                    listOfNotNull(
                        if (task.categoryOrPersonal == "work") "Work" else "Personal",
                        steps.takeIf { it.isNotEmpty() }?.let { list -> "${list.count { it.done }}/${list.size} steps" },
                        task.dueTime?.take(5),
                        repeatLabel(task.frequency, task.plannedDate?.let(LocalDate::parse) ?: LocalDate.now()),
                    ).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel)
                }
            }
            // One tap on the cross marks not done (tap again to undo); it hides once the task is done.
            if (!task.isDone) {
                NotDoneButton(
                    selected = notDone,
                    description = "Mark not done",
                    onClick = { onMarkNotDone(task, if (notDone) "" else NOT_DONE_WITHOUT_REASON, "") },
                )
            }
        }
    }
}

/**
 * The task's checklist as a popup. Ticking the last step finishes the task and closes the
 * popup; a new step can be added at the bottom.
 */
@Composable
private fun TaskStepsDialog(
    task: TaskEntity,
    onChange: (List<TaskStep>) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    var steps by remember(task.id) { mutableStateOf(task.stepList()) }
    val done = steps.count { it.done }
    val allDone = steps.isNotEmpty() && done == steps.size
    var finishedHere by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(finishedHere) {
        if (finishedHere) {
            delay(700)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium)
                if (steps.isNotEmpty()) {
                    Text(
                        if (allDone) "All steps done" else "$done of ${steps.size} steps done",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (allDone) Apple.colors.green else Apple.colors.secondaryLabel,
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (steps.isEmpty()) {
                    Text(
                        "No steps yet. Add the instructions to follow, one at a time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Apple.colors.secondaryLabel,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                steps.forEachIndexed { index, step ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        CompletionCircle(
                            checked = step.done,
                            onCheckedChange = { checked ->
                                steps = steps.mapIndexed { i, s -> if (i == index) s.copy(done = checked) else s }
                                onChange(steps)
                                if (steps.all { it.done }) finishedHere = true
                            },
                            tint = Apple.colors.green,
                            modifier = Modifier.semantics { contentDescription = "Step ${index + 1}: ${step.text}" },
                        )
                        Text(
                            step.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (step.done) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                InsetGroup(Modifier.padding(top = 8.dp)) {
                    StepInput(onAdd = {
                        steps = steps + TaskStep(it)
                        onChange(steps)
                    })
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = onEdit) { Text("Edit task", fontWeight = FontWeight.Normal) } },
    )
}

/** Asked after a habit is marked not done: both fields are optional, and Skip keeps the mark. */
@Composable
fun NotDoneNoteDialog(
    title: String,
    initialReason: String,
    initialNote: String,
    onSave: (String, String) -> Unit,
    onSkip: () -> Unit,
    reasonLabel: String = "What got in the way? (optional)",
    noteLabel: String = "Note for next time (optional)",
) {
    var reason by remember { mutableStateOf(initialReason) }
    var note by remember { mutableStateOf(initialNote) }
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Not done", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                AppleTextField(reason, { reason = it.take(240) }, label = { Text(reasonLabel) }, modifier = Modifier.fillMaxWidth())
                AppleTextField(note, { note = it.take(400) }, label = { Text(noteLabel) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onSave(reason, note) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onSkip) { Text("Skip", fontWeight = FontWeight.Normal) } },
    )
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

private fun greeting(now: LocalTime): String =
    when (now.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
