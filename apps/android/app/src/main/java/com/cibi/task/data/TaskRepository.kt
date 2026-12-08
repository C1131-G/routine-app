package com.cibi.task.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class TaskRepository(
    private val context: Context,
    private val dao: TaskDao,
    private val reviews: ReviewDao,
    private val supabase: SupabaseClient,
) {
    private val syncMutex = Mutex()

    fun observe(ownerId: String) = dao.observeActive(ownerId)

    fun observeDay(
        ownerId: String,
        day: String,
    ) = dao.observeDay(ownerId, day)

    fun observeReviews(ownerId: String) = reviews.observe(ownerId)

    suspend fun add(
        ownerId: String,
        title: String,
        day: String,
        time: String?,
        frequency: String,
        category: String,
        steps: List<TaskStep>,
    ) {
        val cleanTitle = title.trim().take(240)
        if (cleanTitle.isEmpty()) return
        val id = UUID.randomUUID().toString()
        dao.upsert(
            TaskEntity(
                id,
                ownerId,
                cleanTitle,
                false,
                now(),
                pending = true,
                plannedDate = day,
                dueTime = time,
                frequency = frequency,
                seriesId = if (frequency == "once") null else id,
                category = category,
                steps = encodeSteps(steps),
            ),
        )
        scheduleSync()
    }

    suspend fun updateTask(
        task: TaskEntity,
        title: String,
        day: String,
        time: String?,
        frequency: String,
        category: String,
        steps: List<TaskStep>,
    ) {
        val cleanTitle = title.trim().take(240)
        if (cleanTitle.isEmpty()) return
        val edited =
            task.copy(
                title = cleanTitle,
                plannedDate = day,
                dueTime = time,
                frequency = frequency,
                seriesId = if (frequency == "once") null else task.seriesId ?: task.id,
                category = category,
                updatedAt = now(),
                pending = true,
                conflict = false,
            )
        dao.upsert(edited.withSteps(steps))
        scheduleSync()
    }

    suspend fun setReviewDetail(
        task: TaskEntity,
        reason: String,
        note: String,
    ) {
        // A blank reason clears the "not done" mark, so the same tap can undo it.
        val cleanReason = reason.trim().take(240).ifBlank { null }
        dao.upsert(
            task.copy(
                isDone = false,
                incompleteReason = cleanReason,
                reviewNote = if (cleanReason == null) null else note.trim().take(2000).ifBlank { null },
                updatedAt = now(),
                pending = true,
                conflict = false,
            ),
        )
        scheduleSync()
    }

    suspend fun completeReview(
        ownerId: String,
        day: String,
        note: String,
        carryIds: Set<String> = emptySet(),
    ): Boolean {
        val dayTasks = dao.all(ownerId).filter { it.deletedAt == null && it.plannedDate == day }
        if (!tasksReadyForReview(dayTasks)) return false
        val current = reviews.byDay(ownerId, day)
        reviews.upsert(
            DailyReview(
                current?.id ?: UUID.randomUUID().toString(),
                ownerId,
                day,
                note.trim().take(2000),
                now(),
                pending = true,
                lastSyncedAt = current?.lastSyncedAt,
            ),
        )
        planNextDay(ownerId, day, carryIds)
        scheduleSync()
        return true
    }

    suspend fun planNextDay(
        ownerId: String,
        day: String,
        carryIds: Set<String>,
    ) {
        val next = LocalDate.parse(day).plusDays(1)
        val existing = dao.all(ownerId)
        existing.filter { it.deletedAt == null && it.plannedDate == day }.forEach { task ->
            val repeatDate = nextRepeatDate(LocalDate.parse(day), task.frequency)
            if (!task.isDone && task.id in carryIds && repeatDate != next) {
                val carryId = UUID.nameUUIDFromBytes("carry:${task.id}:$next".toByteArray()).toString()
                if (existing.none { it.id == carryId }) {
                    dao.upsert(
                        task.copy(
                            id = carryId,
                            plannedDate = next.toString(),
                            frequency = "once",
                            seriesId = null,
                            isDone = false,
                            incompleteReason = null,
                            reviewNote = null,
                            updatedAt = now(),
                            lastSyncedAt = null,
                            pending = true,
                            conflict = false,
                        ),
                    )
                }
            }
            if (repeatDate != null) {
                val key = task.seriesId ?: task.id
                val date = repeatDate.toString()
                if (existing.none { it.deletedAt == null && it.plannedDate == date && it.seriesId == key }) {
                    dao.upsert(
                        task.copy(
                            id = UUID.nameUUIDFromBytes("repeat:$key:$date".toByteArray()).toString(),
                            plannedDate = date,
                            seriesId = key,
                            isDone = false,
                            // Each repeat starts with a fresh checklist.
                            steps = encodeSteps(task.stepList().map { it.reset() }),
                            incompleteReason = null,
                            reviewNote = null,
                            updatedAt = now(),
                            lastSyncedAt = null,
                            pending = true,
                            conflict = false,
                        ),
                    )
                }
            }
        }
        scheduleSync()
    }

    /**
     * Saves the checklist. The task follows its steps: every step done finishes it, any step
     * marked not done marks it not done, and otherwise it stays open.
     */
    suspend fun setSteps(
        task: TaskEntity,
        steps: List<TaskStep>,
    ) {
        dao.upsert(task.copy(updatedAt = now(), pending = true, conflict = false).withSteps(steps))
        scheduleSync()
    }

    /** Saves the order the person dragged the tasks into, top to bottom. */
    suspend fun reorder(tasks: List<TaskEntity>) {
        val stamp = now()
        tasks.forEachIndexed { index, task ->
            if (task.sortOrder != index) {
                dao.upsert(task.copy(sortOrder = index, updatedAt = stamp, pending = true, conflict = false))
            }
        }
        scheduleSync()
    }

    suspend fun setDone(
        task: TaskEntity,
        done: Boolean,
    ) {
        dao.upsert(
            task.copy(
                isDone = done,
                // Finishing by hand ticks every step; reopening a fully ticked task unticks them.
                steps =
                    when {
                        done -> encodeSteps(task.stepList().map { it.copy(done = true, notDone = false) })
                        task.stepList().let { it.isNotEmpty() && it.all { step -> step.done } } ->
                            encodeSteps(task.stepList().map { it.reset() })
                        else -> task.steps
                    },
                incompleteReason = null,
                reviewNote = null,
                updatedAt = now(),
                pending = true,
                conflict = false,
            ),
        )
        scheduleSync()
    }

    /** Removes the task, and for a repeating task every later copy, so it stops coming back. */
    suspend fun delete(task: TaskEntity) {
        val stamp = now()
        val series = task.seriesId
        val day = task.plannedDate
        dao
            .all(task.ownerId)
            .filter { other ->
                other.deletedAt == null &&
                    (
                        other.id == task.id ||
                            (series != null && other.seriesId == series && day != null && (other.plannedDate ?: "") >= day)
                    )
            }.forEach { dao.upsert(it.copy(deletedAt = stamp, updatedAt = stamp, pending = true, conflict = false)) }
        scheduleSync()
    }

    /** A day needs a review reminder only if it has tasks and hasn't been reviewed yet. */
    suspend fun needsDailyReview(
        ownerId: String,
        day: String,
    ): Boolean = dao.all(ownerId).any { it.deletedAt == null && it.plannedDate == day } && reviews.byDay(ownerId, day) == null

    suspend fun pendingCount(ownerId: String) = dao.pendingCount(ownerId) + reviews.pendingCount(ownerId)

    suspend fun clear() {
        dao.clear()
        reviews.clear()
    }

    suspend fun resolveConflict(
        task: TaskEntity,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("tasks")
                .select {
                    filter { eq("id", task.id) }
                }.decodeList<RemoteTask>()
                .firstOrNull()
        if (keepLocal) {
            dao.upsert(task.copy(updatedAt = now(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false))
            scheduleSync()
        } else if (remote != null) {
            dao.upsert(remote.toLocal())
        }
    }

    /** Pushes local changes now, or as soon as there is a connection. */
    fun scheduleSync() = enqueueSync(ExistingWorkPolicy.REPLACE)

    /**
     * Pulls the latest from the cloud while the app is open. It waits for a connection, and never
     * cancels a sync already under way.
     */
    fun refresh() = enqueueSync(ExistingWorkPolicy.KEEP)

    private fun enqueueSync(policy: ExistingWorkPolicy) {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = OneTimeWorkRequestBuilder<TaskSyncWorker>().setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniqueWork("routine-task-sync", policy, request)
    }

    suspend fun sync(ownerId: String) =
        syncMutex.withLock {
            val remoteBefore =
                supabase
                    .from("tasks")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteTask>()
                    .associateBy { it.id }

            dao.pending(ownerId).forEach { local ->
                val remote = remoteBefore[local.id]
                if (remote != null && local.lastSyncedAt != null && Instant.parse(remote.updatedAt) != Instant.parse(local.lastSyncedAt)) {
                    dao.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("tasks").upsert(local.toRemote())
                    dao.markSynced(local.id, local.updatedAt)
                }
            }

            val localById = dao.all(ownerId).associateBy { it.id }
            val remoteTasks =
                supabase
                    .from("tasks")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteTask>()
            remoteTasks.forEach { remote ->
                val local = localById[remote.id]
                if (local == null || !local.pending) dao.upsert(remote.toLocal())
            }
            goneFromCloud(localById.values, remoteTasks.map { it.id }, { it.id }, { it.pending }, { it.lastSyncedAt })
                .forEach { dao.deleteById(it.id) }
            reviews.pending(ownerId).forEach { local ->
                supabase.from("daily_reviews").upsert(local.toRemote())
                reviews.markSynced(local.id, local.updatedAt)
            }
            val localReviews = reviews.all(ownerId).associateBy { it.id }
            supabase
                .from("daily_reviews")
                .select {
                    filter { eq("user_id", ownerId) }
                }.decodeList<RemoteReview>()
                .forEach { remote ->
                    val local = localReviews[remote.id]
                    if (local == null || !local.pending) reviews.upsert(remote.toLocal())
                }
        }

    private fun now() = Instant.now().toString()
}

/** A task with steps is never ticked by hand: its steps decide whether it is done, not done or open. */
private fun TaskEntity.withSteps(steps: List<TaskStep>): TaskEntity {
    val encoded = encodeSteps(steps)
    val kept = if (encoded == null) emptyList() else copy(steps = encoded).stepList()
    return when {
        kept.isEmpty() -> copy(steps = null)
        kept.all { it.done } -> copy(steps = encoded, isDone = true, incompleteReason = null, reviewNote = null)
        kept.any { it.notDone } -> copy(steps = encoded, isDone = false, incompleteReason = NOT_DONE_WITHOUT_REASON)
        else -> copy(steps = encoded, isDone = false, incompleteReason = null, reviewNote = null)
    }
}
