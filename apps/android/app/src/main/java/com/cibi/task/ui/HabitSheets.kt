@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalLayoutApi::class)

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cibi.task.data.HABIT_INTERVALS
import com.cibi.task.data.HabitEntity
import com.cibi.task.data.habitScheduleLabel
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val EVERY_DAY = 0b1111111
private const val WEEKDAYS = 0b0011111
private val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@Stable
class HabitDraft(
    title: String,
    kind: String,
    cue: String,
    mask: Int,
    startDate: LocalDate,
    interval: Int? = null,
) {
    var title by mutableStateOf(title)
    var kind by mutableStateOf(kind)
    var cue by mutableStateOf(cue)
    var mask by mutableIntStateOf(mask)
    var startDate by mutableStateOf(startDate)

    /** Every N days; null means the chosen weekdays in [mask]. */
    var interval by mutableStateOf(interval)
    val quit: Boolean get() = kind == "quit"
    val daysReady: Boolean get() = interval != null || mask != 0
    val ready: Boolean get() = title.isNotBlank() && daysReady
}

/** New habit in three steps: what, when it happens, then the plan in one sentence. */
@Composable
fun NewHabitSheet(
    today: LocalDate,
    onDismiss: () -> Unit,
    onCreate: (title: String, kind: String, cue: String, mask: Int, startDate: String, interval: Int?) -> Unit,
) {
    val draft = remember { HabitDraft("", "build", "", EVERY_DAY, today) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    StepSheet(
        title = "New habit",
        step = step,
        steps = 3,
        onStep = { step = it },
        onDismiss = onDismiss,
        nextEnabled = if (step == 0) draft.title.isNotBlank() else draft.daysReady,
        finishLabel = "Start habit",
        onFinish = { onCreate(draft.title.trim(), draft.kind, draft.cue.trim(), draft.mask, draft.startDate.toString(), draft.interval) },
    ) { shown ->
        when (shown) {
            0 -> {
                StepQuestion("What habit?")
                HabitPreview(draft)
                KindCards(draft)
                BigTitleField(
                    draft.title,
                    { draft.title = it.take(120) },
                    if (draft.quit) "What will you stop?" else "What will you do?",
                    autoFocus = false,
                    onDone = { if (draft.title.isNotBlank()) step = 1 },
                )
            }
            1 -> {
                StepQuestion("When does it happen?", "Tie it to something you already do. It's easier to remember.")
                CueField(draft)
                DaysCards(draft)
                StartPicks(draft, today)
            }
            else -> {
                StepQuestion("Your plan")
                SummaryCard(planSentence(draft), planLines(draft, today))
                InsetGroup {
                    Text(
                        "Your first goal is 1 day. Then 3, 5 and 7. Missing a single day doesn't undo your progress.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Apple.colors.secondaryLabel,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        }
    }
}

/** Editing a habit: every field on one page. Archive and delete stay on the habit's own page. */
@Composable
fun EditHabitSheet(
    habit: HabitEntity,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (title: String, kind: String, cue: String, mask: Int, startDate: String, interval: Int?) -> Unit,
) {
    val draft =
        remember(
            habit.id,
        ) { HabitDraft(habit.title, habit.kind, habit.cue, habit.daysMask, LocalDate.parse(habit.startDate), habit.intervalDays) }
    EditSheet(
        title = "Edit habit",
        saveEnabled = draft.ready,
        onDismiss = onDismiss,
        onSave = { onSave(draft.title.trim(), draft.kind, draft.cue.trim(), draft.mask, draft.startDate.toString(), draft.interval) },
    ) {
        KindCards(draft)
        BigTitleField(draft.title, { draft.title = it.take(120) }, "Habit", autoFocus = false)
        CueField(draft)
        DaysCards(draft)
        StartPicks(draft, today)
    }
}

/** How the habit will look in the list, updating as it is typed: colour, icon and name. */
@Composable
private fun HabitPreview(draft: HabitDraft) {
    val accent = habitAccent(draft.title)
    InsetGroup {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
            HabitIconTile(draft.quit, accent, size = 48)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    draft.title.trim().ifEmpty { if (draft.quit) "A habit to leave" else "A habit to build" },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (draft.title.isBlank()) Apple.colors.tertiaryLabel else MaterialTheme.colorScheme.onSurface,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StreakFlame(0, size = 16.dp, style = MaterialTheme.typography.labelMedium)
                    Text("  ·  First goal: 1 day", style = MaterialTheme.typography.labelMedium, color = Apple.colors.secondaryLabel)
                }
            }
        }
    }
}

@Composable
private fun KindCards(draft: HabitDraft) {
    SegmentedControl(
        options = listOf("Build", "Leave"),
        selectedIndex = if (draft.quit) 1 else 0,
        onSelect = { draft.kind = if (it == 1) "quit" else "build" },
    )
}

@Composable
private fun CueField(draft: HabitDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Cue (optional)")
        AppleTextField(
            draft.cue,
            { draft.cue = it.take(240) },
            label = { Text("After I…") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
    }
}

@Composable
private fun DaysCards(draft: HabitDraft) {
    val every = draft.interval
    val custom = every == null && draft.mask != EVERY_DAY && draft.mask != WEEKDAYS
    val onDays: (Int) -> Unit = { mask ->
        draft.interval = null
        draft.mask = mask
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldLabel("How often")
        OptionCard(
            Icons.Rounded.WbSunny,
            "Every day",
            "The steadiest way to build it",
            every == null && draft.mask == EVERY_DAY,
            { onDays(EVERY_DAY) },
        )
        OptionCard(Icons.Rounded.Weekend, "Weekdays", "Monday to Friday", every == null && draft.mask == WEEKDAYS, { onDays(WEEKDAYS) })
        OptionCard(
            Icons.Rounded.DateRange,
            "Chosen days",
            "Pick the days below",
            custom,
            { if (!custom) onDays(0b0010101) },
        )
        Reveal(custom) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    dayNames.forEachIndexed { index, name ->
                        val bit = 1 shl index
                        ChoicePill(name, selected = draft.mask and bit != 0, onClick = { draft.mask = draft.mask xor bit })
                    }
                }
                if (draft.mask == 0) {
                    Text(
                        "Choose at least one day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Apple.colors.red,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
        OptionCard(
            Icons.Rounded.Repeat,
            "Every few days",
            "Like a haircut every 15 days",
            every != null,
            { if (every == null) draft.interval = 15 },
        )
        Reveal(every != null) {
            IntervalPicker(every ?: 15) { draft.interval = it }
        }
    }
}

/** Quick spans plus a stepper; any day of each round counts, so early or late by a day is fine. */
@Composable
private fun IntervalPicker(
    days: Int,
    onChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3, 7, 10, 14, 15, 30).forEach { span ->
                ChoicePill("$span days", selected = days == span, onClick = { onChange(span) })
            }
        }
        InsetGroup {
            CellRow(contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)) {
                Text("Every $days days", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { onChange((days - 1).coerceIn(HABIT_INTERVALS)) }, enabled = days > HABIT_INTERVALS.first) {
                    Icon(Icons.Rounded.Remove, contentDescription = "One day less", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onChange((days + 1).coerceIn(HABIT_INTERVALS)) }, enabled = days < HABIT_INTERVALS.last) {
                    Icon(Icons.Rounded.Add, contentDescription = "One day more", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Text(
            "Do it any day within each $days-day round. Your streak counts rounds.",
            style = MaterialTheme.typography.bodySmall,
            color = Apple.colors.secondaryLabel,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun StartPicks(
    draft: HabitDraft,
    today: LocalDate,
) {
    val context = LocalContext.current
    val other = draft.startDate != today && draft.startDate != today.plusDays(1)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FieldLabel("Start")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill("Today", selected = draft.startDate == today, onClick = { draft.startDate = today })
            ChoicePill("Tomorrow", selected = draft.startDate == today.plusDays(1), onClick = { draft.startDate = today.plusDays(1) })
            ChoicePill(
                if (other) draft.startDate.format(DateTimeFormatter.ofPattern("EEE, d MMM")) else "Another day",
                selected = other,
                onClick = { showDatePicker(context, draft.startDate) { draft.startDate = it } },
            )
        }
    }
}

/** The plan as one sentence: "After breakfast, I will read 10 pages." */
private fun planSentence(draft: HabitDraft): String {
    val title = draft.title.trim()
    val verb = if (draft.quit) "I'll stick to “$title”" else "I will ${title.replaceFirstChar { it.lowercase() }}"
    val cue = draft.cue.trim().trimEnd('.', ',')
    return if (cue.isEmpty()) "$verb." else "$cue, $verb."
}

private fun planLines(
    draft: HabitDraft,
    today: LocalDate,
): List<String> {
    val days = habitScheduleLabel(draft.mask, draft.interval)
    val start =
        when (draft.startDate) {
            today -> "Starts today"
            today.plusDays(1) -> "Starts tomorrow"
            else -> "Starts " + draft.startDate.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
        }
    return listOf(if (draft.quit) "Leave · $days" else "Build · $days", start)
}
