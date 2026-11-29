@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cibi.task.data.TaskEntity
import kotlinx.coroutines.flow.Flow

private val indigo = Color(0xFF4B5BD6)
private val paper = Color(0xFFFBFAF8)

@Composable
fun RoutineScreen(
    configured: Boolean,
    loading: Boolean,
    busy: Boolean,
    ownerId: String?,
    locked: Boolean,
    message: String?,
    tasks: Flow<List<TaskEntity>>?,
    onSignIn: (String, String) -> Unit,
    onUnlock: () -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
) {
    MaterialTheme(
        colorScheme =
            if (isSystemInDarkTheme()) {
                darkColorScheme(primary = Color(0xFF8E9AF3))
            } else {
                lightColorScheme(primary = indigo, background = paper, surface = Color.White)
            },
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            when {
                !configured ->
                    CenterMessage(
                        "Routine needs a Supabase project",
                        "Set the project URL and publishable key in the build environment.",
                    )
                loading -> CenterMessage("Opening Routine", "Loading your saved session…", progress = true)
                ownerId == null -> LoginScreen(busy, message, onSignIn)
                locked ->
                    CenterMessage(
                        "Welcome back",
                        message ?: "Unlock to continue with your plan.",
                        action = "Unlock",
                        onAction = onUnlock,
                    )
                else -> TaskHome(tasks, message, onAddTask, onToggleTask, onResolveConflict, onSync, onSignOut)
            }
        }
    }
}

@Composable
private fun CenterMessage(
    title: String,
    detail: String,
    progress: Boolean = false,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (progress) CircularProgressIndicator()
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null && onAction != null) {
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
private fun LoginScreen(
    busy: Boolean,
    message: String?,
    onSignIn: (String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center) {
        Text("Routine", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Text("Welcome back", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        Text("Sign in to your private space.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (message != null) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { onSignIn(email, password) },
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (busy) "Signing in…" else "Sign in") }
    }
}

@Composable
private fun TaskHome(
    taskFlow: Flow<List<TaskEntity>>?,
    message: String?,
    onAddTask: (String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onResolveConflict: (TaskEntity, Boolean) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
) {
    val tasks by requireNotNull(taskFlow).collectAsState(initial = emptyList())
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(28.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onSync) { Text("Sync") }
        }
        Text("A little progress counts.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, label = { Text("Add a task") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = {
                onAddTask(draft)
                draft = ""
            }, enabled = draft.isNotBlank(), modifier = Modifier.padding(start = 8.dp)) {
                Text("Add")
            }
        }
        Spacer(Modifier.height(20.dp))
        LazyColumn(modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(tasks, key = { it.id }) { task ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Checkbox(checked = task.isDone, onCheckedChange = { onToggleTask(task) })
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(task.title)
                        if (task.conflict) {
                            Text("Needs sync review", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                            Row {
                                OutlinedButton(onClick = { onResolveConflict(task, true) }) { Text("Keep mine") }
                                OutlinedButton(onClick = { onResolveConflict(task, false) }) { Text("Use cloud") }
                            }
                        } else if (task.pending) {
                            Text(
                                "Saved on phone",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("Sign out") }
        Spacer(Modifier.height(18.dp))
    }
}
