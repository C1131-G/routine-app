package com.cibi.task.data

import io.github.jan.supabase.SupabaseClient
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

class HabitRepository(
    private val habits: HabitDao,
    private val checkins: HabitCheckinDao,
    supabase: SupabaseClient,
    private val scheduleSync: () -> Unit,
) {
    private val syncEngine = HabitSync(habits, checkins, supabase)

    fun observeHabits(ownerId: String) = habits.observe(ownerId)

    fun observeCheckins(ownerId: String) = checkins.observe(ownerId)

    suspend fun add(
        ownerId: String,
        title: String,
        kind: String,
        cue: String,
        daysMask: Int,
        startDate: String,
        intervalDays: Int? = null,
    ) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || kind !in listOf("build", "quit") || daysMask !in 1..127) return
        if (intervalDays != null && intervalDays !in HABIT_INTERVALS) return
        LocalDate.parse(startDate)
        habits.upsert(
            HabitEntity(
                id = UUID.randomUUID().toString(),
                ownerId = ownerId,
                title = cleanTitle,
                kind = kind,
                cue = cue.trim().take(240),
                daysMask = daysMask,
                startDate = startDate,
                updatedAt = Instant.now().toString(),
                pending = true,
                intervalDays = intervalDays,
            ),
        )
        scheduleSync()
    }

    suspend fun edit(
        habit: HabitEntity,
        title: String,
        kind: String,
        cue: String,
        daysMask: Int,
        startDate: String,
        intervalDays: Int? = null,
    ) {
        val cleanTitle = title.trim().take(120)
        if (cleanTitle.isEmpty() || kind !in listOf("build", "quit") || daysMask !in 1..127) return
        if (intervalDays != null && intervalDays !in HABIT_INTERVALS) return
        LocalDate.parse(startDate)
        habits.upsert(
            habit.copy(
                title = cleanTitle,
                kind = kind,
                cue = cue.trim().take(240),
                daysMask = daysMask,
                startDate = startDate,
                intervalDays = intervalDays,
                updatedAt = Instant.now().toString(),
                pending = true,
                conflict = false,
            ),
        )
        scheduleSync()
    }

    suspend fun setArchived(
        habit: HabitEntity,
        archived: Boolean,
    ) {
        habits.upsert(
            habit.copy(
                archivedAt = if (archived) Instant.now().toString() else null,
                updatedAt = Instant.now().toString(),
                pending = true,
                conflict = false,
            ),
        )
        scheduleSync()
    }

    /** Saves the order the person dragged their habits into, top to bottom. */
    suspend fun reorder(ordered: List<HabitEntity>) {
        val stamp = Instant.now().toString()
        ordered.forEachIndexed { index, habit ->
            if (habit.sortOrder != index) habits.upsert(habit.copy(sortOrder = index, updatedAt = stamp, pending = true, conflict = false))
        }
        scheduleSync()
    }

    /** Needs a connection: the cloud copy is removed too, so it can't sync back. */
    suspend fun delete(habit: HabitEntity) = syncEngine.deleteHabit(habit)

    suspend fun checkIn(
        habit: HabitEntity,
        day: String,
        succeeded: Boolean,
        note: String,
    ) {
        val date = LocalDate.parse(day)
        val id = UUID.nameUUIDFromBytes("habit:${habit.id}:$day".toByteArray()).toString()
        val existing = checkins.all(habit.ownerId).firstOrNull { it.id == id }
        if (existing == null && !isHabitScheduled(habit, date)) return
        checkins.upsert(
            HabitCheckin(
                id = id,
                ownerId = habit.ownerId,
                habitId = habit.id,
                checkinDate = day,
                succeeded = succeeded,
                note = note.trim().take(1000),
                updatedAt = Instant.now().toString(),
                pending = true,
                lastSyncedAt = existing?.lastSyncedAt,
            ),
        )
        scheduleSync()
    }

    suspend fun pendingCount(ownerId: String) = habits.pendingCount(ownerId) + checkins.pendingCount(ownerId)

    suspend fun clear() {
        checkins.clear()
        habits.clear()
    }

    suspend fun sync(ownerId: String) = syncEngine.sync(ownerId)

    suspend fun resolveHabitConflict(
        habit: HabitEntity,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveHabitConflict(habit, keepLocal)
        scheduleSync()
    }

    suspend fun resolveCheckinConflict(
        checkin: HabitCheckin,
        keepLocal: Boolean,
    ) {
        syncEngine.resolveCheckinConflict(checkin, keepLocal)
        scheduleSync()
    }
}
