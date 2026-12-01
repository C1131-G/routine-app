package com.cibi.task.data

// Saved as the reason when a task is marked not done; tasks carry no written reason.
const val NOT_DONE_WITHOUT_REASON = "Not done"

fun tasksReadyForReview(tasks: List<TaskEntity>): Boolean = tasks.isNotEmpty() && tasks.all { it.isDone || it.isMarkedNotDone }

val TaskEntity.isMarkedNotDone: Boolean
    get() = !isDone && !incompleteReason.isNullOrBlank()

/** Tasks saved before categories existed count as personal. */
val TaskEntity.categoryOrPersonal: String
    get() = if (category == "work") "work" else "personal"
