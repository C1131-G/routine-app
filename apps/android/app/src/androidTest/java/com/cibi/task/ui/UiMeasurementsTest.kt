package com.cibi.task.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnySibling
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.cibi.task.data.DailyReview
import com.cibi.task.data.HabitCheckin
import com.cibi.task.data.HabitEntity
import com.cibi.task.data.HabitRepository
import com.cibi.task.data.RoutineDatabase
import com.cibi.task.data.TaskEntity
import com.cibi.task.data.WeeklyReview
import com.cibi.task.data.WeeklyReviewRepository
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Manual viewport evidence. Run only with -Pandroid.testInstrumentationRunnerArguments.uiAudit=true. */
@RunWith(AndroidJUnit4::class)
class UiMeasurementsTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun captureRequestedScreens() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("UI audit is manual only", args.getString("uiAudit") == "true")
        val profile = args.getString("uiAuditDevice") ?: "phone"
        require(profile in setOf("phone", "tablet", "compact", "large-text"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        // Unified Test Platform copies this directory before uninstalling the app.
        val additionalOutput = requireNotNull(args.getString("additionalTestOutputDir"))
        val output = File(additionalOutput, "ui-audit/$profile")
        check(output.mkdirs() || output.isDirectory)
        val owner = "ui-audit-owner"
        val today = LocalDate.now()
        val now = "${today}T09:00:00Z"
        val database = Room.inMemoryDatabaseBuilder(context, RoutineDatabase::class.java).build()
        val client = createSupabaseClient("https://example.supabase.co", "ui-audit") { install(Postgrest) }

        try {
            runBlocking {
                database.tasks().upsert(
                    TaskEntity(
                        "task-open",
                        owner,
                        "Plan tomorrow's most important work and review the notes",
                        false,
                        now,
                        pending = true,
                        conflict = true,
                        plannedDate = today.toString(),
                        dueTime = "09:30",
                        frequency = "daily",
                    ),
                )
                database.tasks().upsert(
                    TaskEntity("task-done", owner, "Morning walk", true, now, plannedDate = today.toString(), dueTime = "07:00"),
                )
                database.habits().upsert(
                    HabitEntity(
                        "habit-build",
                        owner,
                        "Read after breakfast",
                        "build",
                        "After breakfast",
                        127,
                        today.minusDays(21).toString(),
                        updatedAt = now,
                    ),
                )
                database.habits().upsert(
                    HabitEntity(
                        "habit-quit",
                        owner,
                        "Avoid sweets",
                        "quit",
                        "After dinner",
                        127,
                        today.minusDays(21).toString(),
                        updatedAt = "${today}T08:00:00Z",
                    ),
                )
                database.habitCheckins().upsert(
                    HabitCheckin("checkin-today", owner, "habit-build", today.toString(), true, "Ten minutes", now),
                )
                database.reviews().upsert(
                    DailyReview("review-last-week", owner, today.minusDays(7).toString(), "Kept the plan small", now),
                )
                database.weeklyReviews().upsert(
                    WeeklyReview(
                        "weekly-current",
                        owner,
                        today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).toString(),
                        "Made progress",
                        "Plan earlier",
                        now,
                    ),
                )
            }

            // No repository mutation or sync callback is invoked by the navigation below.
            val habits = HabitRepository(database.habits(), database.habitCheckins(), client) {}
            val weekly = WeeklyReviewRepository(database.weeklyReviews(), client) {}
            val screen = mutableStateOf("home")
            composeRule.setContent {
                RoutineScreen(
                    configured = screen.value != "unconfigured",
                    loading = screen.value == "loading",
                    busy = false,
                    ownerId = if (screen.value in setOf("home", "empty", "locked")) owner else null,
                    locked = screen.value == "locked",
                    unlockRetryAvailable = screen.value == "locked",
                    message = if (screen.value == "login-error") "Check your email and password." else null,
                    tasks = if (screen.value == "empty") flowOf(emptyList()) else database.tasks().observeActive(owner),
                    reviews = database.reviews().observe(owner),
                    habitRepository = habits,
                    weeklyReviewRepository = weekly,
                    onSignIn = { _, _ -> },
                    onUnlock = {},
                    onAddTask = { _, _, _, _, _, _ -> },
                    onEditTask = { _, _, _, _, _, _, _ -> },
                    onReviewDetail = { task, reason, note ->
                        runBlocking {
                            database.tasks().upsert(task.copy(incompleteReason = reason, reviewNote = note))
                        }
                    },
                    onCompleteReview = { _, _ -> },
                    onToggleTask = {},
                    onResolveConflict = { _, _ -> },
                    onSync = {},
                    onSignOut = {},
                    onExport = {},
                    onImport = {},
                    onDeleteData = {},
                )
            }

            composeRule.waitUntil(10_000) {
                composeRule.onAllNodes(hasText("Morning walk")).fetchSemanticsNodes().isNotEmpty()
            }
            // The seeded open task is in conflict, so sync asks once with a popup.
            capture(output, "sync-conflict")
            composeRule.onNodeWithText("Keep this phone's").performClick()
            composeRule.onAllNodes(hasText("Morning walk") and hasClickAction()).onFirst().performClick()
            capture(output, "task-steps")
            composeRule.onNodeWithContentDescription("Close").performClick()
            composeRule.onAllNodes(hasText("Morning walk") and hasClickAction()).onFirst().performTouchInput { longClick() }
            capture(output, "task-edit")
            composeRule.onNodeWithText("Weekly").performScrollTo()
            capture(output, "task-edit-options")
            composeRule.onNodeWithContentDescription("Close").performClick()
            capture(output, "today")
            composeRule.onNodeWithText("Review this day").assertDoesNotExist()
            // Not done is one tap on the cross, with no follow-up.
            composeRule
                .onNode(
                    hasContentDescription("Mark not done") and
                        hasAnySibling(hasText("Plan tomorrow's most important work and review the notes")),
                ).performScrollTo()
                .performClick()
            capture(output, "mark-not-done")
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodes(hasText("Review this day")).fetchSemanticsNodes().isNotEmpty()
            }
            capture(output, "today-ready")
            composeRule.onNodeWithText("Review this day").performScrollTo().performClick()
            composeRule.onNodeWithText("Evening review").performScrollTo()
            capture(output, "daily-review")
            composeRule.onNodeWithText("Finish review and plan tomorrow").performScrollTo()
            capture(output, "daily-review-footer")

            composeRule.onAllNodes(hasText("Habits") and hasClickAction()).onFirst().performClick()
            capture(output, "habits-list")
            // Habit rows work like tasks: the pill records a slip and offers an optional note,
            // and the circle checks in, which starts a streak and celebrates it.
            composeRule.onNodeWithText("Slipped").performScrollTo().performClick()
            capture(output, "habit-missed-reflection")
            composeRule.onNodeWithText("Skip").performClick()
            composeRule.onNodeWithContentDescription("Mark stayed away").performScrollTo().performClick()
            composeRule.waitUntil(10_000) {
                composeRule.onAllNodes(hasText("Continue")).fetchSemanticsNodes().isNotEmpty()
            }
            capture(output, "streak-celebration")
            composeRule.onNodeWithText("Continue").performClick()
            composeRule.onNodeWithContentDescription("Create a habit").performClick()
            capture(output, "habits-editor")
            composeRule.onNodeWithText("Cancel").performClick()
            composeRule.onAllNodes(hasText("Read after breakfast") and hasClickAction()).onFirst().performClick()
            capture(output, "habits-detail")
            composeRule.onNodeWithText("Daily check-in").performScrollTo()
            capture(output, "habits-checkin")
            composeRule.onNodeWithText("Not done").performScrollTo().performClick()
            composeRule.onNodeWithText("What will help next time? (optional)").performScrollTo()
            capture(output, "habits-checkin-missed")
            composeRule.onNodeWithContentDescription("Edit habit").performClick()
            capture(output, "habits-edit")
            composeRule.onNodeWithText("Weekdays").performScrollTo()
            capture(output, "habits-edit-days")
            composeRule.onNodeWithContentDescription("Close").performClick()
            composeRule.onNodeWithContentDescription("Back to Habits").performScrollTo().performClick()

            composeRule.onAllNodes(hasText("Progress") and hasClickAction()).onFirst().performClick()
            capture(output, "progress")
            composeRule.onNodeWithText("What worked this week?").performScrollTo()
            capture(output, "progress-weekly")
            composeRule.onNodeWithText("Update weekly review").performScrollTo()
            capture(output, "progress-weekly-footer")

            composeRule.onAllNodes(hasText("Settings") and hasClickAction()).onFirst().performClick()
            capture(output, "settings")
            composeRule.onNodeWithText("Delete all Crou data").performScrollTo().performClick()
            capture(output, "settings-delete")

            composeRule.runOnIdle { screen.value = "login" }
            capture(output, "login")
            composeRule.runOnIdle { screen.value = "login-error" }
            capture(output, "login-error")
            composeRule.runOnIdle { screen.value = "loading" }
            capture(output, "loading")
            composeRule.runOnIdle { screen.value = "locked" }
            capture(output, "locked")
            composeRule.runOnIdle { screen.value = "unconfigured" }
            capture(output, "unconfigured")
            composeRule.runOnIdle { screen.value = "empty" }
            capture(output, "today-empty")
        } finally {
            database.close()
        }
    }

    private fun capture(
        output: File,
        name: String,
    ) {
        composeRule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        android.os.SystemClock.sleep(150)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull("Could not capture $name", bitmap)
        FileOutputStream(File(output, "$name.png")).use { stream ->
            requireNotNull(bitmap).compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        bitmap?.recycle()

        val density = instrumentation.targetContext.resources.displayMetrics.density
        val nodes = JSONArray()
        composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().forEach { node ->
            val bounds = node.boundsInWindow
            val touchBounds = node.touchBoundsInRoot
            val label = node.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
            val description = node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
            nodes.put(
                JSONObject()
                    .put("id", node.id)
                    .put("label", label ?: description ?: "")
                    .put("text", label ?: "")
                    .put("contentDescription", description ?: "")
                    .put("role", node.config.getOrNull(SemanticsProperties.Role)?.toString() ?: "")
                    .put("enabled", node.config.getOrNull(SemanticsProperties.Disabled) == null)
                    .put("boundsPx", rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
                    .put("boundsDp", rect(bounds.left / density, bounds.top / density, bounds.right / density, bounds.bottom / density))
                    .put(
                        "touchBoundsDp",
                        rect(
                            touchBounds.left / density,
                            touchBounds.top / density,
                            touchBounds.right / density,
                            touchBounds.bottom / density,
                        ),
                    ),
            )
        }
        val report =
            JSONObject()
                .put("screen", name)
                .put("density", density)
                .put("coordinateSpace", "boundsInWindow in window coordinates; touchBoundsInRoot in Compose root coordinates")
                .put("clickableNodes", nodes)
        File(output, "$name.json").writeText(report.toString(2))
    }

    private fun rect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) = JSONObject()
        .put("left", left)
        .put("top", top)
        .put("right", right)
        .put("bottom", bottom)
        .put("width", right - left)
        .put("height", bottom - top)
}
