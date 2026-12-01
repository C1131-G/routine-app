@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalMaterial3Api::class)

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.TaskStep
import com.cibi.task.data.reset
import com.cibi.task.data.stepList
import kotlinx.coroutines.delay

/**
 * A task's steps, laid out like the Today list: a progress ring, then each step as a row with
 * the tick on the left, and a row to add another. Ticking the last step finishes the task and
 * closes the sheet.
 */
@Composable
fun TaskStepsSheet(
    task: TaskEntity,
    onChange: (List<TaskStep>) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var steps by remember(task.id) { mutableStateOf(task.stepList()) }
    val done = steps.count { it.done }
    val allDone = steps.isNotEmpty() && done == steps.size
    var finishedHere by remember(task.id) { mutableStateOf(false) }
    LaunchedEffect(finishedHere) {
        if (finishedHere) {
            delay(800)
            onDismiss()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Apple.colors.groupedBackground) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Apple.gutter),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Apple.colors.secondaryLabel)
                }
                Text("Steps", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
                IconButton(onClick = onEdit, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit task", tint = MaterialTheme.colorScheme.primary)
                }
            }
            InsetGroup {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    ProgressRingBadge(done, steps.size, size = 56.dp, stroke = 7.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                steps.isEmpty() -> "No steps yet"
                                allDone -> "All steps done"
                                else -> "$done of ${steps.size} steps done"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (allDone) Apple.colors.green else Apple.colors.secondaryLabel,
                        )
                    }
                }
            }
            SectionHeader("Steps")
            InsetGroup {
                ReorderColumn(
                    items = steps,
                    itemKey = { System.identityHashCode(it) },
                    onDrop = {
                        steps = it
                        onChange(steps)
                    },
                    divider = { CellDivider(start = 60.dp) },
                ) { step, handle, _ ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        CompletionCircle(
                            checked = step.done,
                            onCheckedChange = { checked ->
                                steps = steps.map { if (it === step) it.copy(done = checked, notDone = false) else it }
                                onChange(steps)
                                // Unticking within the pause cancels the auto-close.
                                finishedHere = steps.all { it.done }
                            },
                            tint = Apple.colors.green,
                            modifier = Modifier.semantics { contentDescription = "Step: ${step.text}" },
                        )
                        // Tap the words to edit them; the grip on the right drags the step.
                        EditableStepText(
                            text = step.text,
                            done = step.done || step.notDone,
                            onChange = { text ->
                                steps = steps.editStep(step, text)
                                onChange(steps)
                            },
                            modifier = Modifier.weight(1f).padding(start = 4.dp),
                        )
                        // Right: not done, as on a task. Tap again to clear it.
                        NotDoneButton(
                            selected = step.notDone,
                            description = "Mark ${step.text} not done",
                            onClick = {
                                steps =
                                    steps.map {
                                        if (it ===
                                            step
                                        ) {
                                            (if (step.notDone) it.reset() else it.copy(done = false, notDone = true))
                                        } else {
                                            it
                                        }
                                    }
                                finishedHere = false
                                onChange(steps)
                            },
                        )
                        DragGrip(handle, "Reorder ${step.text}")
                    }
                }
                if (steps.isNotEmpty()) CellDivider()
                StepInput(onAdd = {
                    steps = steps + TaskStep(it)
                    onChange(steps)
                })
            }
            SectionFooter(
                "Tick a step when it's done or tap the cross when it isn't; tap either again to undo. Tap a step's words to edit it.",
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
