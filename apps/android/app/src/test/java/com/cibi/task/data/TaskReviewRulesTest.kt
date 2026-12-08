package com.cibi.task.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskReviewRulesTest {
    private fun task(
        id: String,
        done: Boolean = false,
        reason: String? = null,
        steps: String? = null,
    ) = TaskEntity(
        id,
        "owner",
        id,
        done,
        "2026-11-30T09:00:00Z",
        plannedDate = "2026-11-30",
        incompleteReason = reason,
        steps = steps,
    )

    @Test
    fun reviewNeedsAnExplicitOutcomeForEveryTask() {
        assertFalse(tasksReadyForReview(emptyList()))
        assertFalse(tasksReadyForReview(listOf(task("open"))))
        assertFalse(tasksReadyForReview(listOf(task("done", done = true), task("open"))))
        assertTrue(tasksReadyForReview(listOf(task("done", done = true), task("missed", reason = "Ran out of time"))))
    }

    @Test
    fun aTaskWithStepsNeverBlocksTheReview() {
        val withSteps = task("steps", steps = """[{"text":"a"},{"text":"b","done":true}]""")
        assertTrue(tasksReadyForReview(listOf(withSteps)))
    }
}
