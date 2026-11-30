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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.NOT_DONE_WITHOUT_REASON
import com.cibi.task.data.ReviewSchedule
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.categoryOrPersonal
import com.cibi.task.data.dayBit
import com.cibi.task.data.isMarkedNotDone
import com.cibi.task.data.repeatLabel
import com.cibi.task.data.tasksReadyForReview
import com.cibi.task.data.weeklyDaysMask
import com.cibi.task.data.weeklyFrequency
import com.cibi.task.data.writtenReason
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val frequencies = listOf("once" to "Once", "daily" to "Daily", "weekly" to "Weekly")
private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Composable
fun PlanningScreen(
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    message: String?,
    onAddTask: (String, String, String?, String, String) -> Unit,
    onEditTask: (TaskEntity, String, String, String?, String, String) -> Unit,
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
    var filter by rememberSaveable { mutableStateOf("all") }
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
                options = listOf("All", "Work", "Personal"),
                selectedIndex =
                    when (filter) {
                        "work" -> 1
                        "personal" -> 2
                        else -> 0
                    },
                onSelect = { filter = listOf("all", "work", "personal")[it] },
            )
            Spacer(Modifier.height(10.dp))
        }
        // Moving to another day slides the list the way the date moved.
        AnimatedContent(
            targetState = selected,
            transitionSpec = { slideAlong(forward = targetState > initialState) },
            label = "planDay",
        ) { day ->
            val dayTasks = tasksFor(day).filter { filter == "all" || it.categoryOrPersonal == filter }
            InsetGroup(Modifier.animateContentSize(Apple.settle())) {
                if (dayTasks.isEmpty()) {
                    CellRow {
                        Text(
                            if (filter == "all") {
                                "Nothing planned yet. Tap + to add the first thing you want to do."
                            } else {
                                "Nothing in ${filter.replaceFirstChar { it.uppercase() }} for this day."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Apple.colors.secondaryLabel,
                        )
                    }
                }
                dayTasks.forEachIndexed { index, task ->
                    key(task.id) {
                        if (index > 0) CellDivider(start = 60.dp)
                        TaskRow(task, onToggleTask, onReviewDetail, onEdit = { editing = task })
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
                        initialCategory = task.category,
                        onSubmit = { title, day, time, frequency, category ->
                            onEditTask(task, title, day, time, frequency, category)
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
                        initialCategory = filter.takeIf { it != "all" },
                        onSubmit = { title, day, time, frequency, category ->
                            onAddTask(title, day, time, frequency, category)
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
    onEdit: () -> Unit,
) {
    var noting by remember(task.id) { mutableStateOf(false) }
    val notDone = task.isMarkedNotDone
    val titleColor by animateColorAsState(
        if (task.isDone || notDone) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
        Apple.settle(),
        label = "taskTitle",
    )
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp)) {
            // The circle shows the outcome (empty, green check, orange cross); tapping it marks done.
            CompletionCircle(
                checked = task.isDone || notDone,
                onCheckedChange = { onToggle(task) },
                tint = if (notDone) Apple.colors.orange else Apple.colors.green,
                mark = if (notDone) Icons.Rounded.Close else Icons.Rounded.Check,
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
                        if (task.categoryOrPersonal == "work") "Work" else "Personal",
                        task.dueTime?.take(5),
                        repeatLabel(task.frequency, task.plannedDate?.let(LocalDate::parse) ?: LocalDate.now()),
                    ).joinToString(" · ")
                if (detail.isNotEmpty()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel)
                }
            }
            // A labelled pill says exactly what it does; it goes away once the task is done.
            if (!task.isDone) {
                NotDoneButton(
                    selected = notDone,
                    description = "Mark not done",
                    onClick = {
                        if (notDone) {
                            onMarkNotDone(task, "", "")
                        } else {
                            onMarkNotDone(task, task.writtenReason ?: NOT_DONE_WITHOUT_REASON, task.reviewNote.orEmpty())
                            noting = true
                        }
                    },
                )
            }
        }
        Reveal(notDone) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(start = 56.dp, end = 8.dp),
            ) {
                Text(
                    task.writtenReason?.let { "Why: $it" } ?: "No note yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (task.writtenReason != null) Apple.colors.orange else Apple.colors.secondaryLabel,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { noting = true }) {
                    Text(
                        if (task.writtenReason == null) "Add note" else "Edit note",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
        }
    }
    if (noting) {
        NotDoneNoteDialog(
            title = task.title,
            initialReason = task.writtenReason.orEmpty(),
            initialNote = task.reviewNote.orEmpty(),
            onSave = { reason, note ->
                onMarkNotDone(task, reason.ifBlank { NOT_DONE_WITHOUT_REASON }, note)
                noting = false
            },
            onSkip = { noting = false },
        )
    }
}

/** Asked right after "Not done": both fields are optional, and Skip keeps the mark. */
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
private fun TaskEditor(
    key: String,
    initialTitle: String,
    initialDate: String,
    initialTime: String?,
    initialFrequency: String,
    submitLabel: String,
    initialCategory: String?,
    onSubmit: (String, String, String?, String, String) -> Unit,
) {
    var category by remember(key) { mutableStateOf(if (initialCategory == "work") "work" else "personal") }
    var title by remember(key) { mutableStateOf(initialTitle) }
    var date by remember(key) { mutableStateOf(LocalDate.parse(initialDate)) }
    var time by remember(key) { mutableStateOf(initialTime?.let { LocalTime.parse(it.take(5)) }) }
    var frequency by remember(key) {
        mutableStateOf(
            if (weeklyDaysMask(initialFrequency, LocalDate.parse(initialDate)) !=
                null
            ) {
                "weekly"
            } else {
                initialFrequency
            },
        )
    }
    var weekMask by remember(key) {
        mutableIntStateOf(weeklyDaysMask(initialFrequency, LocalDate.parse(initialDate)) ?: dayBit(LocalDate.parse(initialDate)))
    }
    val chosenFrequency = if (frequency == "weekly") weeklyFrequency(weekMask, date) else frequency
    Column {
        AppleTextField(title, { title = it.take(240) }, label = { Text("Task") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(12.dp))
        SegmentedControl(
            options = listOf("Personal", "Work"),
            selectedIndex = if (category == "work") 1 else 0,
            onSelect = { category = if (it == 1) "work" else "personal" },
        )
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
                onSubmit(title.trim(), date.toString(), time?.toString(), chosenFrequency, category)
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

private fun greeting(now: LocalTime): String =
    when (now.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
