package com.cibi.task.data

// Saved as the reason when a task is marked not done; tasks carry no written reason.
const val NOT_DONE_WITHOUT_REASON = "Not done"

/** A task with steps follows its steps, so it never needs a mark of its own to be reviewed. */
val TaskEntity.needsMark: Boolean
    get() = !isDone && !isMarkedNotDone && stepList().isEmpty()

fun tasksReadyForReview(tasks: List<TaskEntity>): Boolean = tasks.isNotEmpty() && tasks.none { it.needsMark }

val TaskEntity.isMarkedNotDone: Boolean
    get() = !isDone && !incompleteReason.isNullOrBlank()

/** Tasks saved before categories existed count as personal. */
val TaskEntity.categoryOrPersonal: String
    get() = if (category == "work") "work" else "personal"
