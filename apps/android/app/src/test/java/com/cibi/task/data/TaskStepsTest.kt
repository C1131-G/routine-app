package com.cibi.task.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskStepsTest {
    private fun task(steps: String?) = TaskEntity("t", "owner", "Clean the bike", false, "2026-12-01T09:00:00Z", steps = steps)

    @Test
    fun stepsRoundTripThroughTheTask() {
        val steps = listOf(TaskStep("Rinse the frame"), TaskStep("Oil the chain", done = true))
        assertEquals(steps, task(encodeSteps(steps)).stepList())
    }

    @Test
    fun blankStepsAreDroppedAndNoStepsIsNull() {
        assertNull(encodeSteps(listOf(TaskStep("  "))))
        assertEquals(listOf(TaskStep("Dry it")), task(encodeSteps(listOf(TaskStep(" Dry it "), TaskStep("")))).stepList())
    }

    @Test
    fun unreadableStepsCountAsNone() {
        assertEquals(emptyList<TaskStep>(), task("not json").stepList())
        assertEquals(emptyList<TaskStep>(), task(null).stepList())
    }

    @Test
    fun notDoneStepsRoundTripAndResetToOpen() {
        val steps = listOf(TaskStep("Pump the tyres", notDone = true))
        assertEquals(steps, task(encodeSteps(steps)).stepList())
        assertEquals(TaskStep("Pump the tyres"), steps.single().reset())
    }

    @Test
    fun stepsWithUnknownFieldsStillRead() {
        assertEquals(listOf(TaskStep("Wash")), task("""[{"text":"Wash","later":true}]""").stepList())
    }
}
