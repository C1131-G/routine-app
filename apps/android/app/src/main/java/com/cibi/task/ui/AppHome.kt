@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
) {
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Today", "Habits", "Library", "Progress", "Settings")
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Text(listOf("◉", "✦", "▤", "◔", "⚙")[index]) },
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
                        onSignOut,
                    )
                1 -> HabitsScreen(ownerId, habits)
                2 -> LibraryScreen(ownerId, reading)
                3 -> ProgressScreen(ownerId, taskFlow, reviewFlow, habits, reading)
                else -> SettingsScreen(message, onSync, onSignOut)
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    message: String?,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineLarge)
        Text("Your plans, habits, and reading are saved on this phone and synced when connected.")
        if (message != null) Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onSync) { Text("Sync now") }
        TextButton(onClick = onSignOut) { Text("Sign out") }
    }
}
