@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cibi.task.BuildConfig
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.TaskStep
import com.cibi.task.data.WeeklyReviewRepository
import kotlinx.coroutines.flow.Flow

@Composable
fun AppHome(
    ownerId: String,
    taskFlow: Flow<List<TaskEntity>>,
    reviewFlow: Flow<List<DailyReview>>,
    habits: HabitRepository,
    weeklyReviews: WeeklyReviewRepository,
    message: String?,
    onAddTask: (String, String, String?, String, String, List<TaskStep>) -> Unit,
    onEditTask: (TaskEntity, String, String, String?, String, String, List<TaskStep>) -> Unit,
    onStepsChange: (TaskEntity, List<TaskStep>) -> Unit,
    onReorder: (List<TaskEntity>) -> Unit,
    onReviewDetail: (TaskEntity, String, String) -> Unit,
    onCompleteReview: (String, String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDeleteData: () -> Unit,
    busy: Boolean,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var focusHabitId by remember { mutableStateOf<String?>(null) }
    val stateHolder = rememberSaveableStateHolder()
    val tabs = listOf("Today", "Habits", "Progress", "Settings")
    val icons = listOf(Icons.Rounded.CheckCircle, Icons.Rounded.Repeat, Icons.Rounded.BarChart, Icons.Rounded.Settings)
    BoxWithConstraints {
        val wide = maxWidth >= 600.dp
        Scaffold { padding ->
            Row(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (wide) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                        tabs.forEachIndexed { index, title ->
                            NavigationRailItem(
                                selected = tab == index,
                                onClick = { tab = index },
                                icon = { Icon(icons[index], contentDescription = null) },
                                label = { Text(title, style = MaterialTheme.typography.labelSmall) },
                                colors =
                                    NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = Color.Transparent,
                                        unselectedIconColor = Apple.colors.secondaryLabel,
                                        unselectedTextColor = Apple.colors.secondaryLabel,
                                    ),
                            )
                        }
                    }
                    VerticalDivider(thickness = 0.5.dp, color = Apple.colors.separator)
                }
                // Content scrolls beneath a floating glass tab bar on phones.
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalBottomBarInset provides if (wide) 0.dp else 84.dp) {
                        stateHolder.SaveableStateProvider(tab) {
                            when (tab) {
                                0 ->
                                    PlanningScreen(
                                        taskFlow,
                                        reviewFlow,
                                        message,
                                        onAddTask,
                                        onEditTask,
                                        onStepsChange,
                                        onReorder,
                                        onReviewDetail,
                                        onCompleteReview,
                                        onToggleTask,
                                        onResolveConflict,
                                        onDeleteTask,
                                        onSync,
                                    )
                                1 ->
                                    HabitsScreen(
                                        ownerId,
                                        habits,
                                        focusHabitId,
                                        onFocusConsumed = { focusHabitId = null },
                                        onReturnToProgress = { tab = 2 },
                                    )
                                2 ->
                                    ProgressScreen(ownerId, taskFlow, reviewFlow, habits, weeklyReviews) { habitId ->
                                        focusHabitId = habitId
                                        tab = 1
                                    }
                                else -> SettingsScreen(message, onSync, onSignOut, onExport, onImport, onDeleteData, busy)
                            }
                        }
                    }
                    if (!wide) {
                        GlassTabBar(
                            titles = tabs,
                            icons = icons,
                            selected = tab,
                            onSelect = { tab = it },
                            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 10.dp).fillMaxWidth(),
                        )
                    }
                }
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
    onImport: () -> Unit,
    onDeleteData: () -> Unit,
    busy: Boolean,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmation by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Apple.gutter)) {
        Spacer(Modifier.height(28.dp))
        LargeTitle("Settings", "Your space, your records.")
        if (message != null) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = Apple.colors.secondaryLabel,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SectionHeader("Your data")
        InsetGroup {
            CellRow {
                Text(
                    "Your plans, habits, and reviews sync to your account automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            CellDivider()
            ActionCell("Sync now", onSync, enabled = !busy)
            CellDivider()
            ActionCell("Export all data", onExport, enabled = !busy)
            CellDivider()
            ActionCell("Import data", onImport, enabled = !busy)
            CellDivider()
            CellRow {
                Text("Cloud", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Text(cloudProject(), style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
            }
        }
        SectionFooter(
            "Export saves everything, including unsynced changes, as a private JSON file. Import adds a file's tasks, " +
                "habits, and reviews to this account and uploads them, so moving to a new Supabase project keeps your data. " +
                "Anything here that's newer stays as it is.",
        )
        ReviewSettingsSection()
        AppUpdateSection()
        SectionHeader("Account")
        InsetGroup {
            ActionCell("Sign out", onSignOut, enabled = !busy)
            CellDivider()
            ActionCell("Delete all Crou data", { confirmDelete = true }, enabled = !busy, destructive = true)
        }
        SectionFooter("Deletes your records from this phone and Supabase. Your sign-in account stays available.")
        BottomBarSpacer()
    }
    if (confirmDelete) {
        val canDelete = !busy && confirmation == "DELETE"
        AlertDialog(
            onDismissRequest = { if (!busy) confirmDelete = false },
            title = { Text("Delete all Crou data?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "This removes your tasks, reviews, habits, and older saved data. Export first if you want a copy. Type DELETE to confirm.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    AppleTextField(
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
                    enabled = canDelete,
                ) { Text("Delete data", color = if (canDelete) Apple.colors.red else Apple.colors.tertiaryLabel) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", fontWeight = FontWeight.Normal) } },
        )
    }
}

/** The Supabase project this build talks to, e.g. "lmgoabswgeugwmjvtpoz", so a switch is easy to confirm. */
private fun cloudProject(): String =
    BuildConfig.SUPABASE_URL
        .substringAfter("://")
        .substringBefore('/')
        .substringBefore(".supabase.co")
        .ifBlank { "Not set" }
