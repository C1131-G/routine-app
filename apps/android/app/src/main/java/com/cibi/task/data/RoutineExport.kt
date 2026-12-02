package com.cibi.task.data

import androidx.room.withTransaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.util.UUID

private const val FORMAT_VERSION = 2

@Serializable
data class RoutineExport(
    val formatVersion: Int = FORMAT_VERSION,
    val exportedAt: String,
    val tasks: List<TaskEntity>,
    val dailyReviews: List<DailyReview>,
    val habits: List<HabitEntity>,
    val habitCheckins: List<HabitCheckin>,
    val weeklyReviews: List<WeeklyReview>,
)

/** What an import wrote, for the message shown afterwards. */
data class ImportSummary(
    val tasks: Int,
    val habits: Int,
    val checkins: Int,
    val reviews: Int,
) {
    val total get() = tasks + habits + checkins + reviews
}

/** The file isn't a Crou export, or it came from a newer version of the app. */
class ImportException(
    message: String,
) : Exception(message)

private val importJson = Json { ignoreUnknownKeys = true }

suspend fun RoutineDatabase.exportJson(ownerId: String): String =
    withTransaction {
        Json.encodeToString(
            RoutineExport(
                exportedAt = Instant.now().toString(),
                tasks = tasks().all(ownerId),
                dailyReviews = reviews().all(ownerId),
                habits = habits().all(ownerId),
                habitCheckins = habitCheckins().all(ownerId),
                weeklyReviews = weeklyReviews().all(ownerId),
            ),
        )
    }

fun parseExport(text: String): RoutineExport {
    val export =
        try {
            importJson.decodeFromString<RoutineExport>(text)
        } catch (_: Exception) {
            throw ImportException("This file isn't a Crou export.")
        }
    if (export.formatVersion > FORMAT_VERSION) throw ImportException("This export came from a newer Crou. Update the app first.")
    return export
}

/**
 * Brings an export into this account. Every imported row is queued to upload, so a new or empty
 * Supabase project fills up on the next sync. Rows already here and as new or newer are kept.
 * Rows from another account get fresh ids derived from the old ones, so they never collide with
 * that account's cloud rows and importing the same file twice updates rather than duplicates.
 */
suspend fun RoutineDatabase.importJson(
    ownerId: String,
    text: String,
): ImportSummary {
    val export = parseExport(text)
    return withTransaction {
        val plan =
            planImport(
                export,
                ownerId,
                LocalRows(
                    tasks().all(ownerId),
                    reviews().all(ownerId),
                    habits().all(ownerId),
                    habitCheckins().all(ownerId),
                    weeklyReviews().all(ownerId),
                ),
            )
        plan.tasks.forEach { tasks().upsert(it) }
        plan.dailyReviews.forEach { reviews().upsert(it) }
        plan.habits.forEach { habits().upsert(it) }
        plan.habitCheckins.forEach { habitCheckins().upsert(it) }
        plan.weeklyReviews.forEach { weeklyReviews().upsert(it) }
        ImportSummary(
            tasks = plan.tasks.size,
            habits = plan.habits.size,
            checkins = plan.habitCheckins.size,
            reviews = plan.dailyReviews.size + plan.weeklyReviews.size,
        )
    }
}

/** What this account already has on the phone. */
data class LocalRows(
    val tasks: List<TaskEntity>,
    val dailyReviews: List<DailyReview>,
    val habits: List<HabitEntity>,
    val habitCheckins: List<HabitCheckin>,
    val weeklyReviews: List<WeeklyReview>,
)

/** The rows to write; anything the phone already has in a newer copy is left out. */
data class ImportPlan(
    val tasks: List<TaskEntity>,
    val dailyReviews: List<DailyReview>,
    val habits: List<HabitEntity>,
    val habitCheckins: List<HabitCheckin>,
    val weeklyReviews: List<WeeklyReview>,
)

fun planImport(
    export: RoutineExport,
    ownerId: String,
    local: LocalRows,
): ImportPlan {
    fun id(
        rowOwner: String,
        old: String,
    ) = if (rowOwner == ownerId) old else UUID.nameUUIDFromBytes("import:$ownerId:$old".toByteArray()).toString()

    fun newer(
        incoming: String,
        existing: String?,
    ) = existing == null || runCatching { Instant.parse(incoming) > Instant.parse(existing) }.getOrDefault(false)

    val tasksById = local.tasks.associateBy { it.id }
    val tasks =
        export.tasks.mapNotNull { row ->
            val newId = id(row.ownerId, row.id)
            val here = tasksById[newId]
            if (!newer(row.updatedAt, here?.updatedAt)) return@mapNotNull null
            row.copy(
                id = newId,
                ownerId = ownerId,
                seriesId = row.seriesId?.let { id(row.ownerId, it) },
                pending = true,
                conflict = false,
                lastSyncedAt = here?.lastSyncedAt,
            )
        }

    val habitsById = local.habits.associateBy { it.id }
    val habitIds = export.habits.associate { it.id to id(it.ownerId, it.id) }
    val habits =
        export.habits.mapNotNull { row ->
            val newId = habitIds.getValue(row.id)
            val here = habitsById[newId]
            if (!newer(row.updatedAt, here?.updatedAt)) return@mapNotNull null
            row.copy(id = newId, ownerId = ownerId, pending = true, conflict = false, lastSyncedAt = here?.lastSyncedAt)
        }

    // One check-in per habit per day: match on that, not on the id.
    val checkinsByDay = local.habitCheckins.associateBy { it.habitId to it.checkinDate }
    val checkins =
        export.habitCheckins.mapNotNull { row ->
            val habitId = habitIds[row.habitId] ?: id(row.ownerId, row.habitId)
            val here = checkinsByDay[habitId to row.checkinDate]
            if (!newer(row.updatedAt, here?.updatedAt)) return@mapNotNull null
            row.copy(
                id = here?.id ?: UUID.nameUUIDFromBytes("habit:$habitId:${row.checkinDate}".toByteArray()).toString(),
                ownerId = ownerId,
                habitId = habitId,
                pending = true,
                conflict = false,
                lastSyncedAt = here?.lastSyncedAt,
            )
        }

    // One review per day and one per week.
    val reviewsByDay = local.dailyReviews.associateBy { it.reviewDate }
    val dailyReviews =
        export.dailyReviews.mapNotNull { row ->
            val here = reviewsByDay[row.reviewDate]
            if (!newer(row.updatedAt, here?.updatedAt)) return@mapNotNull null
            row.copy(id = here?.id ?: id(row.ownerId, row.id), ownerId = ownerId, pending = true, lastSyncedAt = here?.lastSyncedAt)
        }

    val weeksByStart = local.weeklyReviews.associateBy { it.weekStart }
    val weeklyReviews =
        export.weeklyReviews.mapNotNull { row ->
            val here = weeksByStart[row.weekStart]
            if (!newer(row.updatedAt, here?.updatedAt)) return@mapNotNull null
            row.copy(
                id = here?.id ?: UUID.nameUUIDFromBytes("weekly:$ownerId:${row.weekStart}".toByteArray()).toString(),
                ownerId = ownerId,
                pending = true,
                conflict = false,
                lastSyncedAt = here?.lastSyncedAt,
            )
        }

    return ImportPlan(tasks, dailyReviews, habits, checkins, weeklyReviews)
}

suspend fun RoutineDatabase.clearAllData() =
    withTransaction {
        weeklyReviews().clear()
        habitCheckins().clear()
        habits().clear()
        reviews().clear()
        tasks().clear()
    }
