@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.data.HabitCheckin
import com.cibi.task.data.HabitEntity
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.isHabitScheduled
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

    androidx.compose.runtime.LaunchedEffect(focusHabitId) {
        if (focusHabitId != null) {
            selectedId = focusHabitId
            returnToProgress = true
            onFocusConsumed()
        }
    }

    if (selected != null) {
        HabitDetail(
            habit = selected,
            checkins = checkins.filter { it.habitId == selected.id },
            today = today,
            message = message,
            onBack = leaveDetail,
            backLabel = if (returnToProgress) "Progress" else "Habits",
            onEdit = { editing = selected },
            onArchive = {
                scope.launch {
                    repository.setArchived(selected, selected.archivedAt == null)
                    message = if (selected.archivedAt == null) "Habit archived" else "Habit restored"
                }
            },
            onCheckIn = { day, succeeded, note ->
                scope.launch {
                    repository.checkIn(selected, day, succeeded, note)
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
                        repository.resolveHabitConflict(selected, keepLocal)
                        message = null
                    } catch (_: Exception) {
                        message = "Connect to resolve this habit."
                    }
                }
            },
        )
    } else {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Text("Habits", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text("Show up for what you want to build or leave behind.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Create a habit") }
            if (message != null) Text(requireNotNull(message), color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            val active = habits.filter { it.archivedAt == null }
            if (active.isEmpty()) Text("No active habits yet. Start with one small action.")
            active.forEach { habit ->
                HabitListRow(
                    habit,
                    checkins,
                    today,
                    onOpen = {
                        returnToProgress = false
                        selectedId = habit.id
                    },
                    onCheckIn = { succeeded ->
                        scope.launch {
                            repository.checkIn(habit, today.toString(), succeeded, "")
                            message = "Check-in saved"
                        }
                    },
                )
                HorizontalDivider()
            }
            val archived = habits.filter { it.archivedAt != null }
            if (archived.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("Archived", style = MaterialTheme.typography.titleMedium)
                archived.forEach { habit ->
                    HabitListRow(
                        habit,
                        checkins,
                        today,
                        onOpen = {
                            returnToProgress = false
                            selectedId = habit.id
                        },
                        onCheckIn = {},
                    )
                    HorizontalDivider()
                }
            }
            Spacer(Modifier.height(24.dp))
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
    onCheckIn: (Boolean) -> Unit,
) {
    val scheduled = isHabitScheduled(habit, today)
    val todayEntry = checkins.firstOrNull { it.habitId == habit.id && it.checkinDate == today.toString() }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(habit.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(
                    if (habit.kind ==
                        "quit"
                    ) {
                        "Leave · ${habit.cue.ifBlank { "No cue added" }}"
                    } else {
                        "Build · ${habit.cue.ifBlank { "No cue added" }}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when {
                        habit.archivedAt != null -> "Archived"
                        !scheduled -> "Not scheduled today"
                        todayEntry == null -> "Check in today"
                        todayEntry.succeeded -> if (habit.kind == "quit") "Stayed away today" else "Done today"
                        else -> if (habit.kind == "quit") "Slip recorded" else "Missed today"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            TextButton(onClick = onOpen) { Text("Details") }
        }
        if (habit.archivedAt == null && scheduled) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = { onCheckIn(true) },
                    enabled = todayEntry?.succeeded != true,
                ) { Text(if (habit.kind == "quit") "Stayed away" else "Done") }
                TextButton(onClick = { onCheckIn(false) }, enabled = todayEntry?.succeeded != false) {
                    Text(if (habit.kind == "quit") "Slipped" else "Missed")
                }
            }
        }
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
    var note by remember(habit.id, day, entry?.updatedAt) { mutableStateOf(entry?.note.orEmpty()) }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onBack) { Text("← $backLabel") }
            Text(habit.title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            Text(if (habit.kind == "quit") "A habit to leave" else "A habit to build", color = MaterialTheme.colorScheme.primary)
            if (habit.cue.isNotBlank()) Text("Cue: ${habit.cue}")
            Text("Scheduled: ${scheduleLabel(habit.daysMask)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) { Text("Edit habit") }
                TextButton(onClick = onArchive) { Text(if (habit.archivedAt == null) "Archive" else "Restore") }
            }
            if (habit.conflict) {
                Text("Habit needs sync review", color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onResolveHabit(true) }) { Text("Keep mine") }
                    TextButton(onClick = { onResolveHabit(false) }) { Text("Use cloud") }
                }
            }
            if (message != null) Text(message, color = MaterialTheme.colorScheme.primary)
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text("Last four weeks", style = MaterialTheme.typography.titleMedium)
            Text("Tap a day to view or correct its check-in.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
        }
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
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(16.dp))
            Text("Daily check-in", style = MaterialTheme.typography.titleLarge)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = { dayText = day.minusDays(1).toString() }) {
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous day")
                }
                CalendarPickerButton(
                    date = day,
                    onDateSelected = { dayText = it.toString() },
                    maxDate = today,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { dayText = day.plusDays(1).toString() }, enabled = day < today) {
                    Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Next day")
                }
            }
            Spacer(Modifier.height(8.dp))
            if (!scheduled && entry == null) {
                Text("Not scheduled on this day.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = outcome == true,
                        onClick = { outcome = true },
                        label = { Text(if (habit.kind == "quit") "Stayed away" else "Done") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    FilterChip(
                        selected = outcome == false,
                        onClick = { outcome = false },
                        label = { Text(if (habit.kind == "quit") "Slipped" else "Missed") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    note,
                    { note = it.take(1000) },
                    label = { Text("What helped or got in the way? (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { outcome?.let { onCheckIn(day.toString(), it, note) } },
                    enabled = outcome != null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (entry == null) "Save check-in" else "Update check-in") }
                if (entry?.pending == true) Text("Saved on phone", style = MaterialTheme.typography.labelSmall)
                if (entry?.conflict == true) {
                    Text("Check-in needs sync review", color = MaterialTheme.colorScheme.error)
                    Row {
                        TextButton(onClick = { onResolve(entry, true) }) { Text("Keep mine") }
                        TextButton(onClick = { onResolve(entry, false) }) { Text("Use cloud") }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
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
