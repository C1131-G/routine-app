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
import java.util.UUID

class TaskRepository(
    private val context: Context,
    private val dao: TaskDao,
    private val supabase: SupabaseClient,
) {
    private val syncMutex = Mutex()

    fun observe(ownerId: String) = dao.observeActive(ownerId)

    suspend fun add(
        ownerId: String,
        title: String,
    ) {
        val cleanTitle = title.trim().take(240)
        if (cleanTitle.isEmpty()) return
        dao.upsert(TaskEntity(UUID.randomUUID().toString(), ownerId, cleanTitle, false, now(), pending = true))
        scheduleSync()
    }

    suspend fun setDone(
        task: TaskEntity,
        done: Boolean,
    ) {
        dao.upsert(task.copy(isDone = done, updatedAt = now(), pending = true, conflict = false))
        scheduleSync()
    }

    suspend fun pendingCount(ownerId: String) = dao.pendingCount(ownerId)

    suspend fun clear() = dao.clear()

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

    fun scheduleSync() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = OneTimeWorkRequestBuilder<TaskSyncWorker>().setConstraints(constraints).build()
        WorkManager.getInstance(context).enqueueUniqueWork("routine-task-sync", ExistingWorkPolicy.REPLACE, request)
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
            supabase
                .from("tasks")
                .select {
                    filter { eq("user_id", ownerId) }
                }.decodeList<RemoteTask>()
                .forEach { remote ->
                    val local = localById[remote.id]
                    if (local == null || !local.pending) dao.upsert(remote.toLocal())
                }
        }

    private fun now() = Instant.now().toString()
}
