@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cibi.task.R
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.WeeklyReviewRepository
import kotlinx.coroutines.flow.Flow

private val indigo = Color(0xFF4453B8)
private val paper = Color(0xFFF8F8F5)

@Composable
fun RoutineScreen(
    configured: Boolean,
    loading: Boolean,
    busy: Boolean,
    ownerId: String?,
    locked: Boolean,
    unlockRetryAvailable: Boolean,
    message: String?,
    tasks: Flow<List<TaskEntity>>?,
    reviews: Flow<List<DailyReview>>?,
    habitRepository: HabitRepository?,
    weeklyReviewRepository: WeeklyReviewRepository?,
    onSignIn: (String, String) -> Unit,
    onUnlock: () -> Unit,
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
) {
    MaterialTheme(
        colorScheme =
            if (isSystemInDarkTheme()) {
                darkColorScheme(
                    primary = Color(0xFFB6C1FF),
                    primaryContainer = Color(0xFF303E89),
                    background = Color(0xFF12131A),
                    surface = Color(0xFF1D1E26),
                    surfaceVariant = Color(0xFF2A2C38),
                )
            } else {
                lightColorScheme(
                    primary = indigo,
                    primaryContainer = Color(0xFFE4E8FF),
                    background = paper,
                    surface = Color.White,
                    surfaceVariant = Color(0xFFF0F1F5),
                    outline = Color(0xFFD9DCE8),
                )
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
                        action = if (unlockRetryAvailable) "Try again" else null,
                        onAction = if (unlockRetryAvailable) onUnlock else null,
                    )
                else ->
                    AppHome(
                        ownerId,
                        requireNotNull(tasks),
                        requireNotNull(reviews),
                        requireNotNull(habitRepository),
                        requireNotNull(weeklyReviewRepository),
                        message,
                        onAddTask,
                        onEditTask,
                        onReviewDetail,
                        onCompleteReview,
                        onToggleTask,
                        onResolveConflict,
                        onSync,
                        onSignOut,
                        onExport,
                        onDeleteData,
                        busy,
                    )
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
        Image(
            painter = painterResource(R.drawable.ic_routine_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
            modifier = Modifier.size(64.dp),
        )
        Spacer(Modifier.height(16.dp))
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
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
                painter = painterResource(R.drawable.ic_routine_mark),
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(36.dp),
            )
            Text(
                "Routine",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(16.dp))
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
            Text(
                message,
                color =
                    if (message.startsWith(
                            "Your Routine data was deleted",
                        )
                    ) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    },
            )
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { onSignIn(email, password) },
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (busy) "Signing in…" else "Sign in") }
    }
}
