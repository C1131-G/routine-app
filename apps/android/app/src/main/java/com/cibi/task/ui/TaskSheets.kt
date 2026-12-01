@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.cibi.task.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.categoryOrPersonal
import com.cibi.task.data.dayBit
import com.cibi.task.data.repeatLabel
import com.cibi.task.data.weeklyDaysMask
import com.cibi.task.data.weeklyFrequency
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val repeatChoices = listOf("once" to "Once", "daily" to "Daily", "weekly" to "Weekly")
private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Everything a task form edits, in one place, so the steps and the edit page share it. */
@Stable
class TaskDraft(
    title: String,
    category: String,
    date: LocalDate,
    time: LocalTime?,
    frequency: String,
) {
    var title by mutableStateOf(title)
    var category by mutableStateOf(category)
    var date by mutableStateOf(date)
        private set
    var time by mutableStateOf(time)
    var repeat by mutableStateOf(if (weeklyDaysMask(frequency, date) != null) "weekly" else frequency)
    var weekMask by mutableIntStateOf(weeklyDaysMask(frequency, date) ?: dayBit(date))

    /** Moving the date also moves an untouched weekly day along with it. */
    fun changeDate(next: LocalDate) {
        if (weekMask == dayBit(date)) weekMask = dayBit(next)
        date = next
    }

    val frequency: String get() = if (repeat == "weekly") weeklyFrequency(weekMask, date) else repeat
    val nameReady: Boolean get() = title.isNotBlank()
    val repeatReady: Boolean get() = repeat != "weekly" || weekMask != 0
}

/**
 * New task in three short steps: what, when, and whether it repeats. One question per step
 * keeps the sheet calm; a progress bar and Back make the path clear.
 */
@Composable
fun NewTaskSheet(
    day: LocalDate,
    today: LocalDate,
    category: String,
    onDismiss: () -> Unit,
    onAdd: (title: String, day: String, time: String?, frequency: String, category: String) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draft = remember { TaskDraft("", category, day, null, "once") }
    var step by rememberSaveable { mutableIntStateOf(0) }
    val steps = 3
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Apple.colors.groupedBackground) {
        Column(modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = Apple.gutter)) {
            SheetHeader(
                leading = if (step == 0) "Cancel" else "Back",
                onLeading = { if (step == 0) onDismiss() else step-- },
                title = "New task",
                trailing = "${step + 1} of $steps",
            )
            StepBar(step, steps)
            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = { slideAlong(forward = targetState > initialState) },
                label = "newTaskStep",
            ) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when (shown) {
                        0 -> {
                            StepTitle("What do you want to do?")
                            NameSection(draft, autoFocus = true, onDone = { if (draft.nameReady) step = 1 })
                        }
                        1 -> {
                            StepTitle("When?")
                            WhenSection(draft, today)
                        }
                        else -> {
                            StepTitle("Does it repeat?")
                            RepeatSection(draft)
                            Summary(draft, today)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            PrimaryButton(
                onClick = {
                    if (step < steps - 1) {
                        step++
                    } else {
                        onAdd(draft.title.trim(), draft.date.toString(), draft.time?.toString(), draft.frequency, draft.category)
                    }
                },
                enabled = if (step == 0) draft.nameReady else draft.repeatReady,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (step < steps - 1) "Next" else "Add to plan") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Editing shows every field on one page: the person already knows the task and wants to fix one thing. */
@Composable
fun EditTaskSheet(
    task: TaskEntity,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, day: String, time: String?, frequency: String, category: String) -> Unit,
    onDelete: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val draft =
        remember(task.id) {
            TaskDraft(
                task.title,
                task.categoryOrPersonal,
                task.plannedDate?.let(LocalDate::parse) ?: today,
                task.dueTime?.let { LocalTime.parse(it.take(5)) },
                task.frequency,
            )
        }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Apple.colors.groupedBackground) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Apple.gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetHeader(
                leading = "Cancel",
                onLeading = onDismiss,
                title = "Edit task",
                trailing = "Save",
                trailingEnabled = draft.nameReady && draft.repeatReady,
                onTrailing = {
                    onSave(draft.title.trim(), draft.date.toString(), draft.time?.toString(), draft.frequency, draft.category)
                },
            )
            NameSection(draft, autoFocus = false, onDone = {})
            WhenSection(draft, today)
            RepeatSection(draft)
            TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (task.frequency == "once") "Delete task" else "Delete and stop repeating",
                    color = Apple.colors.red,
                    fontWeight = FontWeight.Normal,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** iOS sheet header: a text action on each side and the title in the middle. */
@Composable
private fun SheetHeader(
    leading: String,
    onLeading: () -> Unit,
    title: String,
    trailing: String,
    trailingEnabled: Boolean = true,
    onTrailing: (() -> Unit)? = null,
) {
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        TextButton(onClick = onLeading, modifier = Modifier.align(Alignment.CenterStart)) {
            Text(leading, fontWeight = FontWeight.Normal)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
        if (onTrailing != null) {
            TextButton(onClick = onTrailing, enabled = trailingEnabled, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text(trailing, fontWeight = FontWeight.SemiBold)
            }
        } else {
            Text(
                trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
            )
        }
    }
}

/** Three short capsules that fill as the steps are done. */
@Composable
private fun StepBar(
    step: Int,
    steps: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(steps) { index ->
            val fill by animateColorAsState(
                if (index <= step) MaterialTheme.colorScheme.primary else Apple.colors.fill,
                Apple.settle(),
                label = "stepFill",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(fill),
            )
        }
    }
}

@Composable
private fun StepTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun NameSection(
    draft: TaskDraft,
    autoFocus: Boolean,
    onDone: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppleTextField(
            draft.title,
            { draft.title = it.take(240) },
            label = { Text("Task") },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
        )
        SegmentedControl(
            options = listOf("Personal", "Work"),
            selectedIndex = if (draft.category == "work") 1 else 0,
            onSelect = { draft.category = if (it == 1) "work" else "personal" },
        )
    }
}

@Composable
private fun WhenSection(
    draft: TaskDraft,
    today: LocalDate,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Day")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill("Today", selected = draft.date == today, onClick = { draft.changeDate(today) })
            ChoicePill("Tomorrow", selected = draft.date == today.plusDays(1), onClick = { draft.changeDate(today.plusDays(1)) })
            val other = draft.date != today && draft.date != today.plusDays(1)
            CalendarPickerButton(
                date = draft.date,
                onDateSelected = { draft.changeDate(it) },
                label = if (other) draft.date.format(DateTimeFormatter.ofPattern("EEE, d MMM")) else "Pick a date",
            )
        }
        Spacer(Modifier.height(8.dp))
        FieldLabel("Time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill("Anytime", selected = draft.time == null, onClick = { draft.time = null })
            ClockPickerButton(time = draft.time, onTimeSelected = { draft.time = it })
        }
    }
}

@Composable
private fun RepeatSection(draft: TaskDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Repeat")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeatChoices.forEach { (choice, label) ->
                ChoicePill(text = label, selected = draft.repeat == choice, onClick = { draft.repeat = choice })
            }
        }
        Reveal(draft.repeat == "weekly") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                FieldLabel("On")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    weekdayNames.forEachIndexed { index, name ->
                        val bit = 1 shl index
                        ChoicePill(
                            text = name,
                            selected = draft.weekMask and bit != 0,
                            onClick = { draft.weekMask = draft.weekMask xor bit },
                        )
                    }
                }
                Text(
                    when (val count = Integer.bitCount(draft.weekMask)) {
                        0 -> "Choose at least one day."
                        1 -> "Once a week"
                        7 -> "Every day"
                        else -> "$count times a week"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (draft.weekMask == 0) Apple.colors.red else Apple.colors.secondaryLabel,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** The finished task in one card, so the last step confirms exactly what will be added. */
@Composable
private fun Summary(
    draft: TaskDraft,
    today: LocalDate,
) {
    val day =
        when (draft.date) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> draft.date.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
        }
    InsetGroup {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(draft.title.trim(), style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(
                    if (draft.category == "work") "Work" else "Personal",
                    day,
                    draft.time?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "Anytime",
                    repeatLabel(draft.frequency, draft.date) ?: "Once",
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
            )
        }
    }
}
