@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalLayoutApi::class)

package com.cibi.task.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.TaskStep
import com.cibi.task.data.categoryOrPersonal
import com.cibi.task.data.dayBit
import com.cibi.task.data.repeatLabel
import com.cibi.task.data.stepList
import com.cibi.task.data.weeklyDaysMask
import com.cibi.task.data.weeklyFrequency
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val weekdayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Everything a task form edits, in one place, so the steps and the edit page share it. */
@Stable
class TaskDraft(
    title: String,
    category: String,
    date: LocalDate,
    time: LocalTime?,
    frequency: String,
    steps: List<TaskStep> = emptyList(),
) {
    var steps by mutableStateOf(steps)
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

/** New task in three short steps: what, when, and whether it repeats. */
@Composable
fun NewTaskSheet(
    day: LocalDate,
    today: LocalDate,
    category: String,
    onDismiss: () -> Unit,
    onAdd: (title: String, day: String, time: String?, frequency: String, category: String, steps: List<TaskStep>) -> Unit,
) {
    val draft = remember { TaskDraft("", category, day, null, "once") }
    var step by rememberSaveable { mutableIntStateOf(0) }
    StepSheet(
        title = "New task",
        step = step,
        steps = 3,
        onStep = { step = it },
        onDismiss = onDismiss,
        nextEnabled = if (step == 0) draft.nameReady else draft.repeatReady,
        finishLabel = "Add to plan",
        onFinish = {
            onAdd(
                draft.title.trim(),
                draft.date.toString(),
                draft.time?.toString(),
                draft.frequency,
                draft.category,
                draft.steps,
            )
        },
    ) { shown ->
        when (shown) {
            0 -> {
                StepQuestion("What do you want to do?")
                BigTitleField(draft.title, { draft.title = it.take(240) }, "Call the dentist", autoFocus = false, onDone = {
                    if (draft.nameReady) step = 1
                })
                CategoryCards(draft)
                StepsEditor(draft)
            }
            1 -> {
                StepQuestion("When?", "Pick a day, and a time if it matters.")
                DayCards(draft, today)
                TimePicks(draft)
            }
            else -> {
                StepQuestion("Does it repeat?")
                RepeatCards(draft)
                SummaryCard(draft.title.trim(), listOf(taskSummary(draft, today)))
            }
        }
    }
}

/** Editing shows every field on one page: the person already knows the task and wants to fix one thing. */
@Composable
fun EditTaskSheet(
    task: TaskEntity,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, day: String, time: String?, frequency: String, category: String, steps: List<TaskStep>) -> Unit,
    onDelete: () -> Unit,
) {
    val draft =
        remember(task.id) {
            TaskDraft(
                task.title,
                task.categoryOrPersonal,
                task.plannedDate?.let(LocalDate::parse) ?: today,
                task.dueTime?.let { LocalTime.parse(it.take(5)) },
                task.frequency,
                task.stepList(),
            )
        }
    EditSheet(
        title = "Edit task",
        saveEnabled = draft.nameReady && draft.repeatReady,
        onDismiss = onDismiss,
        onSave = {
            onSave(
                draft.title.trim(),
                draft.date.toString(),
                draft.time?.toString(),
                draft.frequency,
                draft.category,
                draft.steps,
            )
        },
        onDelete = onDelete,
        deleteDescription = if (task.frequency == "once") "Delete task" else "Delete and stop repeating",
    ) {
        BigTitleField(draft.title, { draft.title = it.take(240) }, "Task", autoFocus = false)
        CategoryCards(draft)
        StepsEditor(draft)
        FieldLabel("Day")
        DayCards(draft, today)
        TimePicks(draft)
        FieldLabel("Repeat")
        RepeatCards(draft)
    }
}

/** Optional instructions, added one line at a time and removable with a tap. */
@Composable
private fun StepsEditor(draft: TaskDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Steps (optional)")
        InsetGroup {
            ReorderColumn(
                items = draft.steps,
                itemKey = { System.identityHashCode(it) },
                onDrop = { draft.steps = it },
                divider = { CellDivider(start = 48.dp) },
            ) { step, handle, _ ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(end = 4.dp)) {
                    DragGrip(handle, "Reorder ${step.text}")
                    EditableStepText(
                        text = step.text,
                        done = false,
                        onChange = { text ->
                            draft.steps = draft.steps.editStep(step, text)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { draft.steps = draft.steps.filter { it !== step } }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove ${step.text}", tint = Apple.colors.tertiaryLabel)
                    }
                }
            }
            if (draft.steps.isNotEmpty()) CellDivider()
            StepInput(onAdd = { draft.steps = draft.steps + TaskStep(it) })
        }
    }
}

/** Replaces [step]'s text, or drops the step when the new text is blank. */
fun List<TaskStep>.editStep(
    step: TaskStep,
    text: String,
): List<TaskStep> = if (text.isBlank()) filter { it !== step } else map { if (it === step) it.copy(text = text) else it }

/**
 * A step's text that becomes a field when tapped. Done or leaving the field saves it; clearing
 * the text removes the step.
 */
@Composable
fun EditableStepText(
    text: String,
    done: Boolean,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editing by remember { mutableStateOf(false) }
    val style =
        MaterialTheme.typography.bodyLarge.copy(
            color = if (done) Apple.colors.secondaryLabel else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (done) FontWeight.Normal else FontWeight.Medium,
        )
    if (editing) {
        var value by remember { mutableStateOf(TextFieldValue(text, TextRange(text.length))) }
        var hadFocus by remember { mutableStateOf(false) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        val finish = {
            if (editing) {
                editing = false
                onChange(value.text.trim())
            }
        }
        BasicTextField(
            value = value,
            onValueChange = { value = it.copy(text = it.text.take(240)) },
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { finish() }),
            modifier =
                modifier
                    .focusRequester(focus)
                    .onFocusChanged {
                        if (it.isFocused) {
                            hadFocus = true
                        } else if (hadFocus) {
                            finish()
                        }
                    }.padding(vertical = 14.dp),
        )
    } else {
        Text(
            text,
            style = style,
            modifier = modifier.clickable(onClickLabel = "Edit step") { editing = true }.padding(vertical = 14.dp),
        )
    }
}

/** One line to type a step; Enter or + adds it and clears the line for the next one. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun StepInput(onAdd: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var added by remember { mutableIntStateOf(0) }
    val bring = remember { BringIntoViewRequester() }
    val keyboardOpen = WindowInsets.isImeVisible
    // Keep this line in view: once the keyboard has finished opening, and again after each new
    // step pushes it down. A short wait lets the new layout settle before scrolling.
    LaunchedEffect(focused, keyboardOpen, added) {
        if (focused) {
            delay(120)
            bring.bringIntoView()
        }
    }
    val add = {
        if (text.isNotBlank()) {
            onAdd(text.trim())
            added++
        }
        text = ""
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(bring)
                .onFocusEvent { focused = it.isFocused }
                .padding(start = 16.dp, end = 4.dp),
    ) {
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(240) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Add a step", style = MaterialTheme.typography.bodyLarge, color = Apple.colors.tertiaryLabel)
                    inner()
                }
            },
        )
        IconButton(onClick = add, enabled = text.isNotBlank()) {
            Icon(
                Icons.Rounded.AddCircle,
                contentDescription = "Add step",
                tint = if (text.isNotBlank()) MaterialTheme.colorScheme.primary else Apple.colors.tertiaryLabel,
            )
        }
    }
}

@Composable
private fun CategoryCards(draft: TaskDraft) {
    SegmentedControl(
        options = listOf("Personal", "Work"),
        selectedIndex = if (draft.category == "work") 1 else 0,
        onSelect = { draft.category = if (it == 1) "work" else "personal" },
    )
}

@Composable
private fun DayCards(
    draft: TaskDraft,
    today: LocalDate,
) {
    val context = LocalContext.current
    val format = DateTimeFormatter.ofPattern("EEE, d MMM")
    val other = draft.date != today && draft.date != today.plusDays(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionCard(Icons.Rounded.WbSunny, "Today", today.format(format), draft.date == today, { draft.changeDate(today) })
        OptionCard(
            Icons.Rounded.WbTwilight,
            "Tomorrow",
            today.plusDays(1).format(format),
            draft.date == today.plusDays(1),
            { draft.changeDate(today.plusDays(1)) },
        )
        OptionCard(
            Icons.Rounded.CalendarMonth,
            "Another day",
            if (other) draft.date.format(format) else "Pick a date",
            other,
            { showDatePicker(context, draft.date) { draft.changeDate(it) } },
        )
    }
}

@Composable
private fun TimePicks(draft: TaskDraft) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill("Anytime", selected = draft.time == null, onClick = { draft.time = null })
            ChoicePill(
                draft.time?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "Custom time",
                selected = draft.time != null,
                onClick = { showTimePicker(context, draft.time) { draft.time = it } },
            )
        }
    }
}

@Composable
private fun RepeatCards(draft: TaskDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OptionCard(Icons.Rounded.Event, "Once", "Just this day", draft.repeat == "once", { draft.repeat = "once" })
        OptionCard(Icons.Rounded.Repeat, "Every day", "Comes back each morning", draft.repeat == "daily", { draft.repeat = "daily" })
        OptionCard(
            Icons.Rounded.DateRange,
            "Weekly",
            "On the days you choose",
            draft.repeat == "weekly",
            { draft.repeat = "weekly" },
        )
        Reveal(draft.repeat == "weekly") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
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

private fun taskSummary(
    draft: TaskDraft,
    today: LocalDate,
): String {
    val day =
        when (draft.date) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> draft.date.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
        }
    return listOfNotNull(
        if (draft.category == "work") "Work" else "Personal",
        day,
        draft.time?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "Anytime",
        repeatLabel(draft.frequency, draft.date) ?: "Once",
    ).joinToString(" · ")
}
