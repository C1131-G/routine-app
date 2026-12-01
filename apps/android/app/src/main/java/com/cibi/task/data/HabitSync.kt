package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant

class HabitSync(
    private val habits: HabitDao,
    private val checkins: HabitCheckinDao,
    private val supabase: SupabaseClient,
) {
    private val mutex = Mutex()

    suspend fun sync(ownerId: String) =
        mutex.withLock {
            val remoteHabits =
                supabase
                    .from("habits")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteHabit>()
                    .associateBy { it.id }
            habits.pending(ownerId).forEach { local ->
                val remote = remoteHabits[local.id]
                if (changedSinceSync(remote?.updatedAt, local.lastSyncedAt)) {
                    habits.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("habits").upsert(local.toRemote())
                    habits.markSynced(local.id, local.updatedAt)
                }
            }
            val localHabits = habits.all(ownerId).associateBy { it.id }
            val remoteHabitList =
                supabase
                    .from("habits")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteHabit>()
            remoteHabitList.forEach { remote ->
                val local = localHabits[remote.id]
                if (local == null || !local.pending) habits.upsert(remote.toLocal())
            }
            goneFromCloud(localHabits.values, remoteHabitList.map { it.id }, { it.id }, { it.pending }, { it.lastSyncedAt })
                .forEach {
                    checkins.deleteForHabit(it.id)
                    habits.delete(it.id)
                }

            val remoteCheckins =
                supabase
                    .from("habit_checkins")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteHabitCheckin>()
                    .associateBy { it.id }
            checkins.pending(ownerId).forEach { local ->
                val remote = remoteCheckins[local.id]
                if (changedSinceSync(remote?.updatedAt, local.lastSyncedAt)) {
                    checkins.markConflict(local.id, local.updatedAt)
                } else {
                    supabase.from("habit_checkins").upsert(local.toRemote())
                    checkins.markSynced(local.id, local.updatedAt)
                }
            }
            val localCheckins = checkins.all(ownerId).associateBy { it.id }
            val remoteCheckinList =
                supabase
                    .from("habit_checkins")
                    .select {
                        filter { eq("user_id", ownerId) }
                    }.decodeList<RemoteHabitCheckin>()
            remoteCheckinList.forEach { remote ->
                val local = localCheckins[remote.id]
                if (local == null || !local.pending) checkins.upsert(remote.toLocal())
            }
            goneFromCloud(localCheckins.values, remoteCheckinList.map { it.id }, { it.id }, { it.pending }, { it.lastSyncedAt })
                .forEach { checkins.deleteById(it.id) }
        }

    /** Deletes the habit and its check-ins from the cloud first, then from this phone. */
    suspend fun deleteHabit(habit: HabitEntity) =
        mutex.withLock {
            supabase.from("habit_checkins").delete { filter { eq("habit_id", habit.id) } }
            supabase.from("habits").delete { filter { eq("id", habit.id) } }
            checkins.deleteForHabit(habit.id)
            habits.delete(habit.id)
        }

    suspend fun resolveHabitConflict(
        habit: HabitEntity,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("habits")
                .select {
                    filter { eq("id", habit.id) }
                }.decodeList<RemoteHabit>()
                .firstOrNull()
        if (keepLocal) {
            habits.upsert(
                habit.copy(updatedAt = Instant.now().toString(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false),
            )
        } else if (remote != null) {
            habits.upsert(remote.toLocal())
        }
    }

    suspend fun resolveCheckinConflict(
        checkin: HabitCheckin,
        keepLocal: Boolean,
    ) {
        val remote =
            supabase
                .from("habit_checkins")
                .select {
                    filter { eq("id", checkin.id) }
                }.decodeList<RemoteHabitCheckin>()
                .firstOrNull()
        if (keepLocal) {
            checkins.upsert(
                checkin.copy(updatedAt = Instant.now().toString(), lastSyncedAt = remote?.updatedAt, pending = true, conflict = false),
            )
        } else if (remote != null) {
            checkins.upsert(remote.toLocal())
        }
    }

    private fun changedSinceSync(
        remoteUpdatedAt: String?,
        lastSyncedAt: String?,
    ): Boolean = remoteUpdatedAt != null && lastSyncedAt != null && Instant.parse(remoteUpdatedAt) != Instant.parse(lastSyncedAt)
}
