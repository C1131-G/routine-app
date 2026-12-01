package com.cibi.task.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One instruction inside a task: open, done, or marked not done, just like a task. */
@Serializable
data class TaskStep(
    val text: String,
    val done: Boolean = false,
    val notDone: Boolean = false,
)

/** Back to open: neither done nor marked not done. */
fun TaskStep.reset() = copy(done = false, notDone = false)

// Lenient, so steps written by a newer version still show.
private val stepJson = Json { ignoreUnknownKeys = true }

/** Steps are stored on the task as a small JSON list, so they sync with the task itself. */
fun TaskEntity.stepList(): List<TaskStep> =
    steps
        ?.let {
            runCatching { stepJson.decodeFromString<List<TaskStep>>(it) }.getOrNull()
        }.orEmpty()

fun encodeSteps(steps: List<TaskStep>): String? =
    steps
        .map { it.copy(text = it.text.trim().take(240)) }
        .filter { it.text.isNotEmpty() }
        .take(40)
        .takeIf { it.isNotEmpty() }
        ?.let { stepJson.encodeToString(it) }
