@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.HabitCheckin
import com.cibi.task.data.HabitEntity
import com.cibi.task.data.HabitReflection
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.encodeHabitReflection
import com.cibi.task.data.habitProgress
import com.cibi.task.data.isHabitScheduled
import com.cibi.task.data.reflection
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HabitsScreen(
    ownerId: String,
    repository: HabitRepository,
    focusHabitId: String? = null,
    onFocusConsumed: () -> Unit = {},
    onReturnToProgress: () -> Unit = {},
) {
    val habitFlow = remember(ownerId, repository) { repository.observeHabits(ownerId) }
    val checkinFlow = remember(ownerId, repository) { repository.observeCheckins(ownerId) }
    val habits by habitFlow.collectAsState(initial = emptyList())
    val checkins by checkinFlow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var returnToProgress by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val selected = habits.firstOrNull { it.id == selectedId }
    val today by rememberLocalDate()

    val leaveDetail = {
        selectedId = null
        message = null
        if (returnToProgress) {
            returnToProgress = false
            onReturnToProgress()
        }
    }
    BackHandler(enabled = selected != null) { leaveDetail() }

    LaunchedEffect(focusHabitId) {
        if (focusHabitId != null) {
            selectedId = focusHabitId
            returnToProgress = true
            onFocusConsumed()
        }
    }

    // List and detail move like an iOS navigation stack: push in from the trailing edge, pop back.
    AnimatedContent(
        targetState = selected?.id,
        transitionSpec = { push(forward = targetState != null) },
        label = "habitStack",
    ) { shownId ->
        val shown = habits.firstOrNull { it.id == shownId }
        if (shown != null) {
            HabitDetail(
                habit = shown,
                checkins = checkins.filter { it.habitId == shown.id },
                today = today,
                message = message,
                onBack = leaveDetail,
                backLabel = if (returnToProgress) "Progress" else "Habits",
                onEdit = { editing = shown },
                onDelete = {
                    scope.launch {
                        try {
                            repository.delete(shown)
                            leaveDetail()
                            message = "Habit deleted"
                        } catch (_: Exception) {
                            message = "Connect to the internet to delete this habit."
                        }
                    }
                },
                onArchive = {
                    scope.launch {
                        repository.setArchived(shown, shown.archivedAt == null)
                        message = if (shown.archivedAt == null) "Habit archived" else "Habit restored"
                    }
                },
                onCheckIn = { day, succeeded, note ->
                    scope.launch {
                        repository.checkIn(shown, day, succeeded, note)
                        message = "Check-in saved"
                    }
                },
                onResolve = { entry, keepLocal ->
                    scope.launch {
                        try {
                            repository.resolveCheckinConflict(entry, keepLocal)
                            message = null
                        } catch (_: Exception) {
                            message = "Connect to resolve this check-in."
                        }
                    }
                },
                onResolveHabit = { keepLocal ->
                    scope.launch {
                        try {
                            repository.resolveHabitConflict(shown, keepLocal)
                            message = null
                        } catch (_: Exception) {
                            message = "Connect to resolve this habit."
                        }
                    }
                },
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { creating = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create a habit", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                LargeTitle("Habits", "Show up for what you want to build or leave behind.")
                if (message != null) {
                    Text(
                        requireNotNull(message),
                        style = MaterialTheme.typography.bodySmall,
                        color = Apple.colors.green,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                    )
                }
                val active = habits.filter { it.archivedAt == null }
                SectionHeader("Active")
                InsetGroup {
                    if (active.isEmpty()) {
                        CellRow {
                            Text(
                                "No active habits yet. Tap + to start with one small action.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Apple.colors.secondaryLabel,
                            )
                        }
                    }
                    active.forEachIndexed { index, habit ->
                        if (index > 0) CellDivider()
                        HabitListRow(
                            habit,
                            checkins,
                            today,
                            onOpen = {
                                returnToProgress = false
                                selectedId = habit.id
                            },
                            onCheckIn = { succeeded, note ->
                                scope.launch {
                                    repository.checkIn(habit, today.toString(), succeeded, note)
                                    message = "Check-in saved"
                                }
                            },
                        )
                    }
                }
                val archived = habits.filter { it.archivedAt != null }
                if (archived.isNotEmpty()) {
                    SectionHeader("Archived")
                    InsetGroup {
                        archived.forEachIndexed { index, habit ->
                            if (index > 0) CellDivider()
                            HabitListRow(
                                habit,
                                checkins,
                                today,
                                onOpen = {
                                    returnToProgress = false
                                    selectedId = habit.id
                                },
                                onCheckIn = { _, _ -> },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (creating || editing != null) {
        HabitEditorDialog(
            habit = editing,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { title, kind, cue, mask, startDate ->
                scope.launch {
                    if (editing == null) {
                        repository.add(ownerId, title, kind, cue, mask, startDate)
                    } else {
                        repository.edit(requireNotNull(editing), title, kind, cue, mask, startDate)
                    }
                    message = "Habit saved on phone"
                }
                creating = false
                editing = null
            },
        )
    }
}

@Composable
private fun HabitListRow(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
    onOpen: () -> Unit,
    onCheckIn: (Boolean, String) -> Unit,
) {
    val scheduled = isHabitScheduled(habit, today)
    val todayEntry = checkins.firstOrNull { it.habitId == habit.id && it.checkinDate == today.toString() }
    var quickOutcome by remember(habit.id) { mutableStateOf<Boolean?>(null) }
    val quit = habit.kind == "quit"
    val progress = remember(habit, checkins, today) { habitProgress(habit, checkins, today) }
    val (status, statusColor) =
        when {
            habit.archivedAt != null -> "Archived" to Apple.colors.secondaryLabel
            !scheduled -> "Not scheduled today" to Apple.colors.secondaryLabel
            todayEntry == null -> "Check in today" to MaterialTheme.colorScheme.primary
            todayEntry.succeeded -> (if (quit) "Stayed away today" else "Done today") to Apple.colors.green
            else -> (if (quit) "Slip recorded" else "Missed today") to Apple.colors.red
        }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(habit.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${if (quit) "Leave" else "Build"} · ${habit.cue.ifBlank { "No cue added" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Apple.colors.secondaryLabel,
                )
                // The status cross-fades when a check-in lands, so the change is noticed but calm.
                AnimatedContent(
                    targetState = status to statusColor,
                    transitionSpec = { fadeIn(Apple.settle()).togetherWith(fadeOut(Apple.settle())) },
                    label = "habitStatus",
                ) { (text, color) ->
                    Text(text, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.padding(top = 2.dp))
                }
                if (habit.archivedAt == null) {
                    Text(
                        if (progress.streak > 0) {
                            "${progress.streak}-day streak · next goal ${progress.next}"
                        } else {
                            "First goal: ${progress.next} day"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (progress.streak > 0) Apple.colors.orange else Apple.colors.secondaryLabel,
                    )
                }
            }
            TextButton(onClick = onOpen, contentPadding = PaddingValues(start = 12.dp, end = 4.dp)) {
                Text("Details", fontWeight = FontWeight.Normal)
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Apple.colors.tertiaryLabel,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (habit.archivedAt == null && scheduled) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            ) {
                // Done saves in one tap; a miss asks what got in the way.
                TintedButton(
                    onClick = { onCheckIn(true, "") },
                    enabled = todayEntry?.succeeded != true,
                    tint = Apple.colors.green,
                ) { Text(if (quit) "Stayed away" else "Done") }
                TextButton(onClick = { quickOutcome = false }, enabled = todayEntry?.succeeded != false) {
                    Text(if (quit) "Slipped" else "Missed", fontWeight = FontWeight.Normal)
                }
            }
        }
    }
    quickOutcome?.let { succeeded ->
        HabitCheckinDialog(
            habit = habit,
            succeeded = succeeded,
            existing = todayEntry,
            onDismiss = { quickOutcome = null },
            onSave = { note ->
                onCheckIn(succeeded, note)
                quickOutcome = null
            },
        )
    }
}

@Composable
private fun HabitDetail(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
    message: String?,
    onBack: () -> Unit,
    backLabel: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onArchive: () -> Unit,
    onCheckIn: (String, Boolean, String) -> Unit,
    onResolve: (HabitCheckin, Boolean) -> Unit,
    onResolveHabit: (Boolean) -> Unit,
) {
    var dayText by rememberSaveable(habit.id) { mutableStateOf(today.toString()) }
    val day = LocalDate.parse(dayText)
    val entry = checkins.firstOrNull { it.checkinDate == day.toString() }
    val scheduled = isHabitScheduled(habit, day)
    var outcome by remember(habit.id, day, entry?.updatedAt) { mutableStateOf(entry?.succeeded) }
    val savedReflection = remember(habit.id, day, entry?.updatedAt) { entry?.reflection() ?: HabitReflection() }
    var achievement by remember(habit.id, day, entry?.updatedAt) { mutableStateOf(savedReflection.achievement) }
    var obstacle by remember(habit.id, day, entry?.updatedAt) { mutableStateOf(savedReflection.obstacle) }
    var nextTime by remember(habit.id, day, entry?.updatedAt) { mutableStateOf(savedReflection.nextTime) }
    val quit = habit.kind == "quit"
    var confirmDelete by remember(habit.id) { mutableStateOf(false) }
    val progress = remember(habit, checkins, today) { habitProgress(habit, checkins, today) }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(12.dp))
        // Navigation bar: back on the leading edge, actions on the trailing edge.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = onBack,
                contentPadding = PaddingValues(start = 0.dp, end = 12.dp),
                modifier = Modifier.semantics { contentDescription = "Back to $backLabel" },
            ) {
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, modifier = Modifier.size(28.dp))
                Text(backLabel, fontWeight = FontWeight.Normal)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Edit habit", fontWeight = FontWeight.Normal) }
        }
        LargeTitle(habit.title, if (quit) "A habit to leave" else "A habit to build")
        Spacer(Modifier.height(16.dp))
        HabitStreakCard(progress, quit)

        SectionHeader("About")
        InsetGroup {
            if (habit.cue.isNotBlank()) {
                DetailCell("Cue", habit.cue)
                CellDivider()
            }
            DetailCell("Scheduled", scheduleLabel(habit.daysMask))
            CellDivider()
            ActionCell(if (habit.archivedAt == null) "Archive" else "Restore", onArchive)
            CellDivider()
            ActionCell("Delete habit", { confirmDelete = true }, destructive = true)
        }
        if (habit.conflict) {
            SectionFooter("Habit needs sync review", color = Apple.colors.red)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                TintedButton(onClick = { onResolveHabit(true) }, modifier = Modifier.weight(1f)) { Text("Keep mine") }
                TintedButton(onClick = { onResolveHabit(false) }, modifier = Modifier.weight(1f)) { Text("Use cloud") }
            }
        }
        if (message != null) SectionFooter(message, color = Apple.colors.green)

        SectionHeader("Calendar")
        InsetGroup {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                ActivityCalendar(
                    today = today,
                    selectedDate = day,
                    stateFor = { date ->
                        val recorded = checkins.firstOrNull { it.checkinDate == date.toString() }
                        when {
                            recorded?.succeeded == true -> ActivityState.Done
                            recorded?.succeeded == false -> ActivityState.Missed
                            !isHabitScheduled(habit, date) -> ActivityState.Unscheduled
                            else -> ActivityState.Empty
                        }
                    },
                    onSelect = { dayText = it.toString() },
                )
            }
        }
        SectionFooter("Tap a day to view or correct its check-in.")

        SectionHeader("Daily check-in")
        InsetGroup {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IconButton(onClick = { dayText = day.minusDays(1).toString() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Previous day",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    CalendarPickerButton(
                        date = day,
                        onDateSelected = { dayText = it.toString() },
                        maxDate = today,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { dayText = day.plusDays(1).toString() }, enabled = day < today) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Next day",
                            tint = if (day < today) MaterialTheme.colorScheme.primary else Apple.colors.tertiaryLabel,
                        )
                    }
                }
                if (!scheduled && entry == null) {
                    Text("Not scheduled on this day.", style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                } else {
                    SegmentedControl(
                        options = listOf(if (quit) "Stayed away" else "Done", if (quit) "Slipped" else "Missed"),
                        selectedIndex =
                            when (outcome) {
                                true -> 0
                                false -> 1
                                null -> null
                            },
                        onSelect = { outcome = it == 0 },
                    )
                    HabitReflectionFields(
                        succeeded = outcome,
                        achievement = achievement,
                        onAchievementChange = { achievement = it },
                        obstacle = obstacle,
                        onObstacleChange = { obstacle = it },
                        nextTime = nextTime,
                        onNextTimeChange = { nextTime = it },
                    )
                    PrimaryButton(
                        onClick = {
                            outcome?.let {
                                onCheckIn(day.toString(), it, encodeHabitReflection(it, HabitReflection(achievement, obstacle, nextTime)))
                            }
                        },
                        enabled = outcome != null && (outcome != false || obstacle.isNotBlank()),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (entry == null) "Save check-in" else "Update check-in") }
                    if (entry?.pending == true) StatusText("Saved on phone")
                    if (entry?.conflict == true) {
                        StatusText("Check-in needs sync review", color = Apple.colors.red)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            TintedButton(onClick = { onResolve(entry, true) }, modifier = Modifier.weight(1f)) { Text("Keep mine") }
                            TintedButton(onClick = { onResolve(entry, false) }, modifier = Modifier.weight(1f)) { Text("Use cloud") }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this habit?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "This removes \"${habit.title}\" and all of its check-ins from this phone and the cloud. You can't undo this.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Delete", color = Apple.colors.red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", fontWeight = FontWeight.Normal) } },
        )
    }
}

@Composable
private fun DetailCell(
    label: String,
    value: String,
) {
    CellRow {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(end = 16.dp))
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = Apple.colors.secondaryLabel)
    }
}

@Composable
private fun HabitCheckinDialog(
    habit: HabitEntity,
    succeeded: Boolean,
    existing: HabitCheckin?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val saved =
        remember(habit.id, succeeded, existing?.updatedAt) {
            existing?.takeIf { it.succeeded == succeeded }?.reflection() ?: HabitReflection()
        }
    var achievement by remember(habit.id, succeeded, existing?.updatedAt) { mutableStateOf(saved.achievement) }
    var obstacle by remember(habit.id, succeeded, existing?.updatedAt) { mutableStateOf(saved.obstacle) }
    var nextTime by remember(habit.id, succeeded, existing?.updatedAt) { mutableStateOf(saved.nextTime) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (succeeded) "Habit done" else "Habit not done", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(habit.title, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
                Spacer(Modifier.height(12.dp))
                HabitReflectionFields(
                    succeeded = succeeded,
                    achievement = achievement,
                    onAchievementChange = { achievement = it },
                    obstacle = obstacle,
                    onObstacleChange = { obstacle = it },
                    nextTime = nextTime,
                    onNextTimeChange = { nextTime = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(encodeHabitReflection(succeeded, HabitReflection(achievement, obstacle, nextTime))) },
                enabled = succeeded || obstacle.isNotBlank(),
            ) {
                Text("Save check-in")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", fontWeight = FontWeight.Normal) } },
    )
}

@Composable
private fun HabitReflectionFields(
    succeeded: Boolean?,
    achievement: String,
    onAchievementChange: (String) -> Unit,
    obstacle: String,
    onObstacleChange: (String) -> Unit,
    nextTime: String,
    onNextTimeChange: (String) -> Unit,
) {
    when (succeeded) {
        true ->
            AppleTextField(
                achievement,
                { onAchievementChange(it.take(1000)) },
                label = { Text("How did you achieve it? (optional)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
            )
        false ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppleTextField(
                    obstacle,
                    { onObstacleChange(it.take(400)) },
                    label = { Text("What cue or obstacle got in the way?") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                AppleTextField(
                    nextTime,
                    { onNextTimeChange(it.take(400)) },
                    label = { Text("What will help next time? (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
            }
        null ->
            Text(
                "Choose the outcome to add a note.",
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
            )
    }
}

private fun scheduleLabel(mask: Int): String =
    if (mask == 127) {
        "Every day"
    } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            .filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            .joinToString(", ")
    }
