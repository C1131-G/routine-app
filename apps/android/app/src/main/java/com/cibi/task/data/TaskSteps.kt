package com.cibi.task.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One instruction inside a task, checked off on its own. */
@Serializable
data class TaskStep(
    val text: String,
    val done: Boolean = false,
)

/** Steps are stored on the task as a small JSON list, so they sync with the task itself. */
fun TaskEntity.stepList(): List<TaskStep> = steps?.let { runCatching { Json.decodeFromString<List<TaskStep>>(it) }.getOrNull() }.orEmpty()

fun encodeSteps(steps: List<TaskStep>): String? =
    steps
        .map { it.copy(text = it.text.trim().take(240)) }
        .filter { it.text.isNotEmpty() }
        .take(40)
        .takeIf { it.isNotEmpty() }
        ?.let { Json.encodeToString(it) }
