package com.cibi.task.data

fun tasksReadyForReview(tasks: List<TaskEntity>): Boolean =
    tasks.isNotEmpty() && tasks.all { it.isDone || !it.incompleteReason.isNullOrBlank() }
