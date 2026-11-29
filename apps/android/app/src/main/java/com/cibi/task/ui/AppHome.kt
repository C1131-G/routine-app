@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.ReadingRepository
import com.cibi.task.data.TaskEntity
import kotlinx.coroutines.flow.Flow

@Composable
fun AppHome(
    ownerId: String,
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    habits: HabitRepository,
    reading: ReadingRepository,
    message: String?,
    onAddTask: (String, String, String?, String) -> Unit,
    onEditTask: (TaskEntity, String, String, String?, String) -> Unit,
    onReviewDetail: (TaskEntity, String, String) -> Unit,
    onCompleteReview: (String, String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
    onExport: () -> Unit,
    onDeleteData: () -> Unit,
    busy: Boolean,
) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Today", "Habits", "Library", "Progress", "Settings")
    val icons = listOf(Icons.Filled.Today, Icons.Filled.AutoAwesome, Icons.Filled.MenuBook, Icons.Filled.Insights, Icons.Filled.Settings)
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icons[index], contentDescription = null) },
                        label = { Text(title) },
                    )
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                0 ->
                    PlanningScreen(
                        taskFlow,
                        reviewFlow,
                        message,
                        onAddTask,
                        onEditTask,
                        onReviewDetail,
                        onCompleteReview,
                        onToggleTask,
                        onResolveConflict,
                        onSync,
                    )
                1 -> HabitsScreen(ownerId, habits)
                2 -> LibraryScreen(ownerId, reading)
                3 -> ProgressScreen(ownerId, taskFlow, reviewFlow, habits, reading)
                else -> SettingsScreen(message, onSync, onSignOut, onExport, onDeleteData, busy)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    message: String?,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
    onExport: () -> Unit,
    onDeleteData: () -> Unit,
    busy: Boolean,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        Text("Your space, your records.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (message != null) Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Your data", style = MaterialTheme.typography.titleLarge)
                Text("Plans, habits, books, and reviews are saved on this phone and synced when connected.")
                TextButton(onClick = onSync, enabled = !busy) { Text("Sync now") }
                TextButton(onClick = onExport, enabled = !busy) { Text("Export all data") }
                Text(
                    "The export includes unsynced changes. Keep the JSON file private.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text("Account", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = onSignOut, enabled = !busy) { Text("Sign out") }
                OutlinedButton(onClick = { confirmDelete = true }, enabled = !busy) { Text("Delete all Routine data") }
                Text(
                    "Deletes your records from this phone and Supabase. Your sign-in account stays available.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("Delete all Routine data?") },
            text = {
                Column {
                    Text(
                        "This removes your tasks, reviews, habits, books, and reading history. Export first if you want a copy. Type DELETE to confirm.",
                    )
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        label = { Text("Type DELETE") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        confirmation = ""
                        onDeleteData()
                    },
                    enabled = !busy && confirmation == "DELETE",
                ) { Text("Delete data", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
