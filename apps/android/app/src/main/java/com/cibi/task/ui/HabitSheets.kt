@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalLayoutApi::class)

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Weekend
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
import com.cibi.task.data.HabitEntity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val EVERY_DAY = 0b1111111
private const val WEEKDAYS = 0b0011111
private val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

// A cue is an existing moment the habit hangs on. Plans phrased "after X, I will Y"
// (implementation intentions) are followed through more reliably than a bare goal.
private val cueIdeas = listOf("After breakfast", "After I brush my teeth", "When I get home", "Before bed", "After lunch")

@Stable
class HabitDraft(
    title: String,
    kind: String,
    cue: String,
    mask: Int,
    startDate: LocalDate,
) {
    var title by mutableStateOf(title)
    var kind by mutableStateOf(kind)
    var cue by mutableStateOf(cue)
    var mask by mutableIntStateOf(mask)
    var startDate by mutableStateOf(startDate)
    val quit: Boolean get() = kind == "quit"
    val ready: Boolean get() = title.isNotBlank() && mask != 0
}

/** New habit in three steps: what, when it happens, then the plan in one sentence. */
@Composable
fun NewHabitSheet(
    today: LocalDate,
    onDismiss: () -> Unit,
    onCreate: (title: String, kind: String, cue: String, mask: Int, startDate: String) -> Unit,
) {
    val draft = remember { HabitDraft("", "build", "", EVERY_DAY, today) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    StepSheet(
        title = "New habit",
        step = step,
        steps = 3,
        onStep = { step = it },
        onDismiss = onDismiss,
        nextEnabled = if (step == 0) draft.title.isNotBlank() else draft.mask != 0,
        finishLabel = "Start habit",
        onFinish = { onCreate(draft.title.trim(), draft.kind, draft.cue.trim(), draft.mask, draft.startDate.toString()) },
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
    onSave: (title: String, kind: String, cue: String, mask: Int, startDate: String) -> Unit,
) {
    val draft = remember(habit.id) { HabitDraft(habit.title, habit.kind, habit.cue, habit.daysMask, LocalDate.parse(habit.startDate)) }
    EditSheet(
        title = "Edit habit",
        saveEnabled = draft.ready,
        onDismiss = onDismiss,
        onSave = { onSave(draft.title.trim(), draft.kind, draft.cue.trim(), draft.mask, draft.startDate.toString()) },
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
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OptionCard(
            Icons.AutoMirrored.Rounded.TrendingUp,
            "Build",
            "Start something",
            selected = !draft.quit,
            onClick = { draft.kind = "build" },
            modifier = Modifier.weight(1f),
            tint = Apple.colors.green,
        )
        OptionCard(
            Icons.Rounded.Block,
            "Leave",
            "Stop something",
            selected = draft.quit,
            onClick = { draft.kind = "quit" },
            modifier = Modifier.weight(1f),
            tint = Apple.colors.orange,
        )
    }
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
        QuickChips(cueIdeas, draft.cue) { draft.cue = it }
    }
}

@Composable
private fun DaysCards(draft: HabitDraft) {
    val custom = draft.mask != EVERY_DAY && draft.mask != WEEKDAYS
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FieldLabel("Days")
        OptionCard(Icons.Rounded.WbSunny, "Every day", "The steadiest way to build it", draft.mask == EVERY_DAY, { draft.mask = EVERY_DAY })
        OptionCard(Icons.Rounded.Weekend, "Weekdays", "Monday to Friday", draft.mask == WEEKDAYS, { draft.mask = WEEKDAYS })
        OptionCard(
            Icons.Rounded.DateRange,
            "Chosen days",
            "Pick the days below",
            custom,
            { if (!custom) draft.mask = 0b0010101 },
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
    val days =
        when (draft.mask) {
            EVERY_DAY -> "Every day"
            WEEKDAYS -> "Weekdays"
            else -> dayNames.filterIndexed { index, _ -> draft.mask and (1 shl index) != 0 }.joinToString(", ")
        }
    val start =
        when (draft.startDate) {
            today -> "Starts today"
            today.plusDays(1) -> "Starts tomorrow"
            else -> "Starts " + draft.startDate.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
        }
    return listOf(if (draft.quit) "Leave · $days" else "Build · $days", start)
}
