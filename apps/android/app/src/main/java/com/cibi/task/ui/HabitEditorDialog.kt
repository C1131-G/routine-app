@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.data.HabitEntity
import java.time.LocalDate

@Composable
fun HabitEditorDialog(
    habit: HabitEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String) -> Unit,
) {
    val key = habit?.id ?: "new"
    var title by remember(key) { mutableStateOf(habit?.title.orEmpty()) }
    var kind by remember(key) { mutableStateOf(habit?.kind ?: "build") }
    var cue by remember(key) { mutableStateOf(habit?.cue.orEmpty()) }
    var mask by remember(key) { mutableIntStateOf(habit?.daysMask ?: 127) }
    var startDate by remember(key) { mutableStateOf(habit?.startDate ?: LocalDate.now().toString()) }
    val validDate = runCatching { LocalDate.parse(startDate) }.isSuccess
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (habit == null) "Create a habit" else "Edit habit") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    title,
                    { title = it.take(120) },
                    label = { Text("What do you want to do or leave?") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "build", onClick = { kind = "build" }, label = { Text("Build") })
                    FilterChip(selected = kind == "quit", onClick = { kind = "quit" }, label = { Text("Leave") })
                }
                OutlinedTextField(
                    cue,
                    { cue = it.take(240) },
                    label = { Text("Cue or situation (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )
                OutlinedTextField(
                    startDate,
                    { startDate = it.take(10) },
                    label = { Text("Start date YYYY-MM-DD") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = !validDate,
                    singleLine = true,
                )
                Text("Days to check in")
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { index, day ->
                        val bit = 1 shl index
                        FilterChip(
                            selected = mask and bit != 0,
                            onClick = { mask = mask xor bit },
                            label = { Text(day) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(title.trim(), kind, cue.trim(), mask, startDate) },
                enabled = title.isNotBlank() && mask != 0 && validDate,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
