@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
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
import com.cibi.task.data.habitRound
import com.cibi.task.data.habitRoundDoneOn
import com.cibi.task.data.habitScheduleLabel
import com.cibi.task.data.isHabitScheduled
import com.cibi.task.data.reflection
import com.cibi.task.data.weekStart
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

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
    var reordering by rememberSaveable { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val selected = habits.firstOrNull { it.id == selectedId }
    val today by rememberLocalDate()
    // A successful check-in for today waits here until the new streak is visible, then celebrates.
    var celebrateFor by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var celebration by remember { mutableStateOf<HabitEntity?>(null) }
    var snoozedConflicts by remember { mutableStateOf(setOf<String>()) }
    val checkInToday: (HabitEntity, Boolean, String) -> Unit = { habit, succeeded, note ->
        if (succeeded) celebrateFor = habit.id to habitProgress(habit, checkins, today).streak
        scope.launch { repository.checkIn(habit, today.toString(), succeeded, note) }
    }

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
                        } catch (_: Exception) {
                            message = "Connect to the internet to delete this habit."
                        }
                    }
                },
                onArchive = {
                    scope.launch {
                        repository.setArchived(shown, shown.archivedAt == null)
                    }
                },
                onCheckIn = { day, succeeded, note ->
                    if (day == today.toString()) {
                        checkInToday(shown, succeeded, note)
                    } else {
                        scope.launch { repository.checkIn(shown, day, succeeded, note) }
                    }
                },
            )
        } else {
            Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
                Spacer(Modifier.height(12.dp))
                // A dragged order wins; habits never moved keep the newest-first order after them.
                val active = habits.filter { it.archivedAt == null }.sortedBy { it.sortOrder ?: Int.MAX_VALUE }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    // The longest running streak, always in view, like Duolingo's top bar.
                    StreakFlame(
                        active.maxOfOrNull { habitProgress(it, checkins, today).streak } ?: 0,
                        size = 24.dp,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    if (active.size > 1) {
                        // Reorder mode: cards become rows with a grip; tap the tick to finish.
                        IconButton(onClick = { reordering = !reordering }) {
                            Icon(
                                if (reordering) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                                contentDescription = if (reordering) "Done reordering" else "Reorder habits",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    IconButton(onClick = { creating = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create a habit", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                LargeTitle("Habits", "Show up for what you want to build or leave behind.")
                if (message != null) {
                    Text(
                        requireNotNull(message),
                        style = MaterialTheme.typography.bodySmall,
                        color = Apple.colors.red,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                    )
                }
                SectionHeader("Active")
                if (active.isEmpty()) {
                    InsetGroup {
                        CellRow {
                            Text(
                                "No active habits yet. Tap + to start with one small action.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Apple.colors.secondaryLabel,
                            )
                        }
                    }
                }
                if (reordering && active.size > 1) {
                    InsetGroup {
                        ReorderColumn(
                            items = active,
                            itemKey = { it.id },
                            onDrop = { ordered -> scope.launch { repository.reorder(ordered) } },
                            divider = { CellDivider(start = 48.dp) },
                        ) { habit, handle, _ ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(end = 16.dp, top = 6.dp, bottom = 6.dp),
                            ) {
                                DragGrip(handle, "Move ${habit.title}")
                                HabitIconTile(quit = habit.kind == "quit", accent = habitAccent(habit.title), size = 32)
                                Text(habit.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    SectionFooter("Drag the grips to put habits in your order, then tap the tick.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        active.forEach { habit ->
                            HabitListRow(
                                habit,
                                checkins,
                                today,
                                onOpen = {
                                    returnToProgress = false
                                    selectedId = habit.id
                                },
                                onCheckIn = { succeeded, note -> checkInToday(habit, succeeded, note) },
                            )
                        }
                    }
                }
                val archived = habits.filter { it.archivedAt != null }
                if (archived.isNotEmpty()) {
                    SectionHeader("Archived")
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        archived.forEach { habit ->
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
                BottomBarSpacer()
            }
        }
    }

    LaunchedEffect(celebrateFor, checkins) {
        val (id, before) = celebrateFor ?: return@LaunchedEffect
        val habit = habits.firstOrNull { it.id == id }
        val saved = checkins.any { it.habitId == id && it.checkinDate == today.toString() && it.succeeded }
        if (habit == null) {
            celebrateFor = null
        } else if (saved) {
            if (habitProgress(habit, checkins, today).streak > before) celebration = habit
            celebrateFor = null
        }
    }
    celebration?.let { habit ->
        val monday = weekStart(today)
        StreakCelebration(
            habitTitle = habit.title,
            progress = habitProgress(habit, checkins, today),
            week =
                (0L..6L).map { offset ->
                    val date = monday.plusDays(offset).toString()
                    checkins.firstOrNull { it.habitId == habit.id && it.checkinDate == date }?.succeeded
                },
            todayIndex = today.dayOfWeek.value - 1,
            onDismiss = { celebration = null },
        )
    }

    // Sync is silent; only a real conflict between devices asks the person to choose.
    val habitConflict = habits.firstOrNull { it.conflict && it.id !in snoozedConflicts }
    val checkinConflict = checkins.firstOrNull { it.conflict && it.id !in snoozedConflicts }
    val resolveFailed = { message = "Connect to the internet to resolve this change." }
    if (habitConflict != null) {
        ConflictDialog(
            itemName = habitConflict.title,
            onKeepLocal = {
                snoozedConflicts = snoozedConflicts + habitConflict.id
                scope.launch { runCatching { repository.resolveHabitConflict(habitConflict, true) }.onFailure { resolveFailed() } }
            },
            onUseCloud = {
                snoozedConflicts = snoozedConflicts + habitConflict.id
                scope.launch { runCatching { repository.resolveHabitConflict(habitConflict, false) }.onFailure { resolveFailed() } }
            },
            onLater = { snoozedConflicts = snoozedConflicts + habitConflict.id },
        )
    } else if (checkinConflict != null) {
        val title = habits.firstOrNull { it.id == checkinConflict.habitId }?.title ?: "Check-in"
        ConflictDialog(
            itemName = "$title, ${LocalDate.parse(checkinConflict.checkinDate).format(DateTimeFormatter.ofPattern("d MMM"))}",
            onKeepLocal = {
                snoozedConflicts = snoozedConflicts + checkinConflict.id
                scope.launch { runCatching { repository.resolveCheckinConflict(checkinConflict, true) }.onFailure { resolveFailed() } }
            },
            onUseCloud = {
                snoozedConflicts = snoozedConflicts + checkinConflict.id
                scope.launch { runCatching { repository.resolveCheckinConflict(checkinConflict, false) }.onFailure { resolveFailed() } }
            },
            onLater = { snoozedConflicts = snoozedConflicts + checkinConflict.id },
        )
    }

    if (creating) {
        NewHabitSheet(
            today = today,
            onDismiss = { creating = false },
            onCreate = { title, kind, cue, mask, startDate, interval ->
                scope.launch { repository.add(ownerId, title, kind, cue, mask, startDate, interval) }
                creating = false
            },
        )
    }
    editing?.let { habit ->
        EditHabitSheet(
            habit = habit,
            today = today,
            onDismiss = { editing = null },
            onSave = { title, kind, cue, mask, startDate, interval ->
                scope.launch { repository.edit(habit, title, kind, cue, mask, startDate, interval) }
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
    val round = if (habit.intervalDays != null && scheduled) habitRound(habit, today) else null
    val roundDone = round != null && habitRoundDoneOn(habit, checkins, today) != null
    var noting by remember(habit.id) { mutableStateOf(false) }
    val quit = habit.kind == "quit"
    val archived = habit.archivedAt != null
    val progress = remember(habit, checkins, today) { habitProgress(habit, checkins, today) }
    val accent = habitAccent(habit.title)
    val (status, statusColor) =
        when {
            archived -> "Archived" to Apple.colors.secondaryLabel
            !scheduled && habit.intervalDays != null ->
                "Starts ${LocalDate.parse(habit.startDate).format(DateTimeFormatter.ofPattern("d MMM"))}" to
                    Apple.colors.secondaryLabel
            !scheduled -> "Rest day" to Apple.colors.secondaryLabel
            round != null && roundDone -> "Done · next round in ${ChronoUnit.DAYS.between(today, round.endInclusive) + 1}d" to accent
            round != null && todayEntry?.succeeded != false ->
                dueLabel(ChronoUnit.DAYS.between(today, round.endInclusive)) to
                    Apple.colors.secondaryLabel
            todayEntry == null -> "Not checked in" to Apple.colors.secondaryLabel
            todayEntry.succeeded -> (if (quit) "Stayed away today" else "Done today") to accent
            else -> (if (quit) "Slip recorded" else "Missed today") to Apple.colors.orange
        }
    val canCheckIn = !archived && scheduled
    val done = todayEntry?.succeeded == true || roundDone
    val notDone = todayEntry?.succeeded == false
    // Each habit is its own card in its own colour; tapping the card opens it.
    Surface(
        onClick = onOpen,
        shape = Apple.cellShape,
        color = Apple.colors.cell,
        modifier = Modifier.fillMaxWidth().alpha(if (archived) 0.6f else 1f),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The colour tile is the check-in: it fills with a tick when done today.
                HabitCheckTile(
                    done = done,
                    enabled = canCheckIn,
                    quit = quit,
                    accent = accent,
                    description = if (quit) "Mark stayed away" else "Mark done",
                    onCheck = { if (!done) onCheckIn(true, "") },
                )
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                    Text(habit.title, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                        if (!archived) StreakFlame(progress.streak, size = 16.dp, style = MaterialTheme.typography.labelMedium)
                        // The status cross-fades when a check-in lands, so the change is noticed but calm.
                        AnimatedContent(
                            targetState = status to statusColor,
                            transitionSpec = { fadeIn(Apple.settle()).togetherWith(fadeOut(Apple.settle())) },
                            label = "habitStatus",
                        ) { (text, color) ->
                            Text(if (!archived) "  ·  $text" else text, style = MaterialTheme.typography.labelMedium, color = color)
                        }
                    }
                }
                if (canCheckIn && !done) {
                    NotDoneButton(
                        selected = notDone,
                        description = if (quit) "Mark slipped" else "Mark not done",
                        onClick = {
                            if (!notDone) onCheckIn(false, "")
                            noting = true
                        },
                    )
                } else {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = Apple.colors.tertiaryLabel,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (!archived) WeekDots(habit, checkins, today, accent)
        }
    }
    if (noting) {
        val saved = todayEntry?.takeIf { !it.succeeded }?.reflection() ?: HabitReflection()
        NotDoneNoteDialog(
            title = habit.title,
            initialReason = saved.obstacle,
            initialNote = saved.nextTime,
            reasonLabel = "What got in the way? (optional)",
            noteLabel = "What will help next time? (optional)",
            onSave = { reason, note ->
                onCheckIn(false, encodeHabitReflection(false, HabitReflection(obstacle = reason, nextTime = note)))
                noting = false
            },
            onSkip = { noting = false },
        )
    }
}

/** The habit's colour tile as a check button: tinted with its icon, or filled with a tick once done. */
@Composable
private fun HabitCheckTile(
    done: Boolean,
    enabled: Boolean,
    quit: Boolean,
    accent: Color,
    description: String,
    onCheck: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val pop = rememberPop(done)
    val fill by animateColorAsState(if (done) accent else accent.copy(alpha = 0.16f), Apple.settle(), label = "tileFill")
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .scale(pop)
                .clip(RoundedCornerShape(15.dp))
                .background(fill)
                .toggleable(
                    value = done,
                    enabled = enabled,
                    role = Role.Checkbox,
                    onValueChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                        onCheck()
                    },
                ).semantics { contentDescription = description },
    ) {
        Icon(
            when {
                done -> Icons.Rounded.Check
                quit -> Icons.Rounded.Block
                else -> Icons.AutoMirrored.Rounded.TrendingUp
            },
            contentDescription = null,
            tint = if (done) Color.White else accent,
            modifier = Modifier.size(24.dp),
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
) {
    var dayText by rememberSaveable(habit.id) { mutableStateOf(today.toString()) }
    val day = LocalDate.parse(dayText)
    val entry = checkins.firstOrNull { it.checkinDate == day.toString() }
    val scheduled = isHabitScheduled(habit, day)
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
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit habit", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete habit", tint = Apple.colors.red)
            }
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
            DetailCell("Scheduled", habitScheduleLabel(habit.daysMask, habit.intervalDays))
            CellDivider()
            ActionCell(if (habit.archivedAt == null) "Archive" else "Restore", onArchive)
        }
        if (message != null) SectionFooter(message, color = Apple.colors.red)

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
                            !isHabitScheduled(habit, date) || habit.intervalDays != null -> ActivityState.Unscheduled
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
                    // Tapping an outcome saves it straight away; there is no separate Save step.
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutcomePill(
                            text = if (quit) "Stayed away" else "Done",
                            selected = entry?.succeeded == true,
                            tint = Apple.colors.green,
                            icon = Icons.Rounded.Check,
                            onClick = { if (entry?.succeeded != true) onCheckIn(day.toString(), true, "") },
                            modifier = Modifier.weight(1f),
                        )
                        OutcomePill(
                            text = if (quit) "Slipped" else "Not done",
                            selected = entry?.succeeded == false,
                            tint = Apple.colors.orange,
                            icon = Icons.Rounded.Close,
                            onClick = { if (entry?.succeeded != false) onCheckIn(day.toString(), false, "") },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Reveal(entry != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HabitReflectionFields(
                                succeeded = entry?.succeeded,
                                achievement = achievement,
                                onAchievementChange = { achievement = it },
                                obstacle = obstacle,
                                onObstacleChange = { obstacle = it },
                                nextTime = nextTime,
                                onNextTimeChange = { nextTime = it },
                            )
                            val edited =
                                HabitReflection(achievement, obstacle, nextTime) != savedReflection
                            // The note button only appears once there is something new to keep.
                            Reveal(edited) {
                                TintedButton(
                                    onClick = {
                                        entry?.let {
                                            onCheckIn(
                                                day.toString(),
                                                it.succeeded,
                                                encodeHabitReflection(it.succeeded, HabitReflection(achievement, obstacle, nextTime)),
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text("Save note") }
                            }
                        }
                    }
                }
            }
        }
        BottomBarSpacer()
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
                    label = { Text("What got in the way? (optional)") },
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

/** How long is left in an every-N-days round. */
private fun dueLabel(daysLeft: Long): String =
    when (daysLeft) {
        0L -> "Due today"
        1L -> "Due by tomorrow"
        else -> "Due within $daysLeft days"
    }
