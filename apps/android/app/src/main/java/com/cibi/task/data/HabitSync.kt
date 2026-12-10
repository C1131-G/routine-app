package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
                if (!cloudWins(remoteHabits[local.id]?.updatedAt, local.updatedAt, local.lastSyncedAt)) {
                    supabase.from("habits").upsert(local.toRemote())
                }
                habits.markSynced(local.id, local.updatedAt)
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
                if (!cloudWins(remoteCheckins[local.id]?.updatedAt, local.updatedAt, local.lastSyncedAt)) {
                    supabase.from("habit_checkins").upsert(local.toRemote())
                }
                checkins.markSynced(local.id, local.updatedAt)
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
}
