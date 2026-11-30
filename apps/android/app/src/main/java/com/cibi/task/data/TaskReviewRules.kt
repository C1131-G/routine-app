package com.cibi.task.data

// Saved when a task is marked not done with one tap, before any reason is written.
const val NOT_DONE_WITHOUT_REASON = "Not done"

fun tasksReadyForReview(tasks: List<TaskEntity>): Boolean = tasks.isNotEmpty() && tasks.all { it.isDone || it.isMarkedNotDone }

val TaskEntity.isMarkedNotDone: Boolean
    get() = !isDone && !incompleteReason.isNullOrBlank()

/** Tasks saved before categories existed count as personal. */
val TaskEntity.categoryOrPersonal: String
    get() = if (category == "work") "work" else "personal"

/** The reason the person wrote, or null when they only tapped "not done". */
val TaskEntity.writtenReason: String?
    get() = incompleteReason?.takeUnless { it.isBlank() || it == NOT_DONE_WITHOUT_REASON }
