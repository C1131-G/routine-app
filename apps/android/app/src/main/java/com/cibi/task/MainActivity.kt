package com.cibi.task

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.work.WorkManager
import com.cibi.task.data.ImportException
import com.cibi.task.data.ReviewReminders
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.TaskStep
import com.cibi.task.ui.RoutineScreen
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

class MainActivity : FragmentActivity() {
    private var ownerId by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(true)
    private var busy by mutableStateOf(false)
    private var locked by mutableStateOf(false)
    private var unlockRetryAvailable by mutableStateOf(false)
    private var autoUnlockRequested = false
    private var message by mutableStateOf<String?>(null)
    private var signingIn = false
    private val app get() = application as RoutineApplication
    private val preferences by lazy { getSharedPreferences("routine-lock", MODE_PRIVATE) }

    // Review reminders are on by default, so the app asks once, after sign-in, to post them.
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private fun askForReminderPermissionOnce() {
        val reviews = getSharedPreferences("routine-reviews", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !reviews.getBoolean("asked-notifications", false) &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            reviews.edit().putBoolean("asked-notifications", true).apply()
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private val credentialResult =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) unlockSucceeded() else unlockRetryAvailable = true
        }

    private val exportResult =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val user = ownerId ?: return@registerForActivityResult
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                busy = true
                try {
                    val json = app.exportJson(user)
                    withContext(Dispatchers.IO) {
                        contentResolver.openOutputStream(uri, "wt")?.use { output ->
                            output.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open export file")
                    }
                    message = "Export saved. Keep this file private; it contains your notes."
                } catch (_: Exception) {
                    message = "Could not save the export. Choose another location and try again."
                } finally {
                    busy = false
                }
            }
        }

    private val importResult =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val user = ownerId ?: return@registerForActivityResult
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                busy = true
                message =
                    try {
                        val text =
                            withContext(Dispatchers.IO) {
                                contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                                    ?: error("Could not open import file")
                            }
                        val summary = app.importJson(user, text)
                        app.tasks.scheduleSync()
                        if (summary.total == 0) {
                            "Nothing new to import. Everything in that file is already here."
                        } else {
                            "Imported ${summary.tasks} tasks, ${summary.habits} habits, ${summary.checkins} check-ins, and " +
                                "${summary.reviews} reviews. They upload to the cloud on the next sync."
                        }
                    } catch (error: ImportException) {
                        error.message
                    } catch (_: Exception) {
                        "Couldn't read that file. Choose a Crou export and try again."
                    } finally {
                        busy = false
                    }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        ReviewReminders.schedule(this)
        // Online, the cloud is the source of truth: refresh on open and every minute while visible.
        // Offline, edits stay on the phone and the queued sync runs once a connection returns.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    if (ownerId != null) app.tasks.refresh()
                    delay(60_000)
                }
            }
        }
        val client = app.supabase
        ownerId = preferences.getString("owner-id", null)
        locked = ownerId != null
        if (client != null) {
            lifecycleScope.launch {
                client.auth.sessionStatus.collect { status ->
                    when (status) {
                        is SessionStatus.Authenticated -> {
                            val restoring = ownerId == null
                            ownerId = status.session.user?.id ?: client.auth.currentUserOrNull()?.id
                            if (restoring) locked = !signingIn && preferences.getBoolean("has-session", false)
                            signingIn = false
                            preferences
                                .edit()
                                .putBoolean("has-session", true)
                                .putString("owner-id", ownerId)
                                .apply()
                            loading = false
                            maybeAutoUnlock()
                            app.tasks.scheduleSync()
                            askForReminderPermissionOnce()
                        }
                        is SessionStatus.NotAuthenticated -> {
                            ownerId = null
                            locked = false
                            autoUnlockRequested = false
                            unlockRetryAvailable = false
                            loading = false
                            preferences
                                .edit()
                                .remove("owner-id")
                                .remove("has-session")
                                .apply()
                        }
                        SessionStatus.Initializing -> loading = true
                        is SessionStatus.RefreshFailure -> {
                            loading = false
                            message = "You're offline. Changes sync automatically when you're back online."
                        }
                    }
                }
            }
        } else {
            loading = false
        }

        setContent {
            RoutineScreen(
                configured = client != null,
                loading = loading,
                busy = busy,
                ownerId = ownerId,
                locked = locked,
                unlockRetryAvailable = unlockRetryAvailable,
                message = message,
                tasks = if (client != null) ownerId?.let { app.tasks.observe(it) } else null,
                reviews = if (client != null) ownerId?.let { app.tasks.observeReviews(it) } else null,
                habitRepository = if (client != null && ownerId != null) app.habits else null,
                weeklyReviewRepository = if (client != null && ownerId != null) app.weeklyReviews else null,
                onSignIn = ::signIn,
                onUnlock = ::unlock,
                onAddTask = ::addTask,
                onEditTask = ::editTask,
                onStepsChange = ::changeSteps,
                onReorder = ::reorderTasks,
                onReviewDetail = ::reviewDetail,
                onCompleteReview = ::completeReview,
                onToggleTask = ::toggleTask,
                onResolveConflict = ::resolveConflict,
                onDeleteTask = ::deleteTask,
                onSync = { app.tasks.scheduleSync() },
                onSignOut = ::signOut,
                onExport = { exportResult.launch("crou-${LocalDate.now()}.json") },
                onImport = { importResult.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                onDeleteData = ::deleteData,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        val backgroundAt = preferences.getLong("background-at", 0L)
        if (ownerId != null && !locked && backgroundAt > 0 && System.currentTimeMillis() - backgroundAt >= 5 * 60_000) {
            locked = true
            autoUnlockRequested = false
        }
    }

    override fun onResume() {
        super.onResume()
        maybeAutoUnlock()
    }

    private fun maybeAutoUnlock() {
        if (loading ||
            ownerId == null ||
            !locked ||
            autoUnlockRequested ||
            !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            return
        }
        autoUnlockRequested = true
        unlockRetryAvailable = false
        unlock()
    }

    override fun onStop() {
        preferences.edit().putLong("background-at", System.currentTimeMillis()).apply()
        super.onStop()
    }

    private fun signIn(
        email: String,
        password: String,
    ) {
        val client = app.supabase ?: return
        busy = true
        message = null
        signingIn = true
        lifecycleScope.launch {
            try {
                client.auth.signInWith(Email) {
                    this.email = email.trim()
                    this.password = password
                }
            } catch (_: Exception) {
                signingIn = false
                message = "Sign-in failed. Check your email, password, and connection."
            } finally {
                busy = false
            }
        }
    }

    private fun addTask(
        title: String,
        day: String,
        time: String?,
        frequency: String,
        category: String,
        steps: List<TaskStep>,
    ) {
        val user = ownerId ?: return
        lifecycleScope.launch { app.tasks.add(user, title, day, time, frequency, category, steps) }
    }

    private fun editTask(
        task: TaskEntity,
        title: String,
        day: String,
        time: String?,
        frequency: String,
        category: String,
        steps: List<TaskStep>,
    ) {
        lifecycleScope.launch { app.tasks.updateTask(task, title, day, time, frequency, category, steps) }
    }

    private fun reorderTasks(tasks: List<TaskEntity>) {
        lifecycleScope.launch { app.tasks.reorder(tasks) }
    }

    private fun changeSteps(
        task: TaskEntity,
        steps: List<TaskStep>,
    ) {
        lifecycleScope.launch { app.tasks.setSteps(task, steps) }
    }

    private fun deleteTask(task: TaskEntity) {
        lifecycleScope.launch { app.tasks.delete(task) }
    }

    private fun reviewDetail(
        task: TaskEntity,
        reason: String,
        note: String,
    ) {
        lifecycleScope.launch { app.tasks.setReviewDetail(task, reason, note) }
    }

    private fun completeReview(
        day: String,
        note: String,
    ) {
        val user = ownerId ?: return
        lifecycleScope.launch {
            if (app.tasks.completeReview(user, day, note)) {
                message = "Review saved. Tomorrow's plan is ready."
            } else {
                message = "Mark every task done or not done before reviewing."
            }
        }
    }

    private fun toggleTask(task: TaskEntity) {
        lifecycleScope.launch { app.tasks.setDone(task, !task.isDone) }
    }

    private fun resolveConflict(
        task: TaskEntity,
        keepLocal: Boolean,
    ) {
        lifecycleScope.launch {
            try {
                app.tasks.resolveConflict(task, keepLocal)
                message = null
            } catch (_: Exception) {
                message = "Connect to the internet to resolve this change."
            }
        }
    }

    private fun signOut() {
        val user = ownerId ?: return
        val client = app.supabase ?: return
        lifecycleScope.launch {
            busy = true
            if (app.tasks.pendingCount(user) + app.habits.pendingCount(user) + app.weeklyReviews.pendingCount(user) > 0) {
                message = "Sync your saved changes before signing out."
            } else {
                try {
                    client.auth.signOut()
                    app.tasks.clear()
                    app.habits.clear()
                    app.weeklyReviews.clear()
                    preferences.edit().clear().apply()
                    ownerId = null
                } catch (_: Exception) {
                    message = "Could not sign out. Try again when online."
                }
            }
            busy = false
        }
    }

    private fun deleteData() {
        ownerId ?: return
        val client = app.supabase ?: return
        if (busy) return
        lifecycleScope.launch {
            busy = true
            preferences.edit().putBoolean("deleting-data", true).apply()
            var remoteDeleted = false
            var localCleared = false
            try {
                withContext(Dispatchers.IO) {
                    WorkManager
                        .getInstance(this@MainActivity)
                        .cancelUniqueWork("routine-task-sync")
                        .result
                        .get()
                }
                client.postgrest.rpc("delete_my_routine_data")
                remoteDeleted = true
                app.clearAllData()
                localCleared = true
                client.auth.signOut()
                preferences.edit().clear().apply()
                ownerId = null
                message = "Your Crou data was deleted."
            } catch (_: Exception) {
                message =
                    when {
                        !remoteDeleted -> "Deletion could not be confirmed. Sync is paused; reconnect and retry deletion."
                        !localCleared -> "Online data was deleted, but phone cleanup failed. Retry deletion before syncing."
                        else -> "Your data was deleted, but sign out failed. Try signing out again."
                    }
            } finally {
                if (localCleared) preferences.edit().remove("deleting-data").apply()
                busy = false
            }
        }
    }

    private fun unlock() {
        unlockRetryAvailable = false
        val allowed =
            if (Build.VERSION.SDK_INT >= 30) {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
        if (BiometricManager.from(this).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) {
            val prompt =
                BiometricPrompt(
                    this,
                    ContextCompat.getMainExecutor(this),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = unlockSucceeded()

                        override fun onAuthenticationError(
                            errorCode: Int,
                            errString: CharSequence,
                        ) {
                            if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                                useDeviceCredential()
                            } else {
                                unlockRetryAvailable = true
                            }
                        }
                    },
                )
            val builder =
                BiometricPrompt.PromptInfo
                    .Builder()
                    .setTitle("Unlock Crou")
                    .setAllowedAuthenticators(allowed)
            if (Build.VERSION.SDK_INT < 30) builder.setNegativeButtonText("Use screen lock")
            prompt.authenticate(builder.build())
        } else {
            useDeviceCredential()
        }
    }

    private fun useDeviceCredential() {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val intent = keyguard.createConfirmDeviceCredentialIntent("Unlock Crou", "Confirm your phone screen lock")
        if (intent == null) {
            message = "Set a screen lock on your phone to unlock Crou."
            unlockRetryAvailable = true
        } else {
            credentialResult.launch(intent)
        }
    }

    private fun unlockSucceeded() {
        locked = false
        autoUnlockRequested = false
        unlockRetryAvailable = false
        message = null
        preferences.edit().putLong("background-at", 0L).apply()
    }
}
