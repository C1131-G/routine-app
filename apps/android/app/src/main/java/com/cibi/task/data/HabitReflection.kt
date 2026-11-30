package com.cibi.task.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class HabitReflection(
    val achievement: String = "",
    val obstacle: String = "",
    val nextTime: String = "",
)

@Serializable
private data class MissedReflection(
    val obstacle: String,
    val nextTime: String,
)

private const val MISSED_NOTE_PREFIX = "habit-reflection-v1:"

fun HabitCheckin.reflection(): HabitReflection {
    if (succeeded) return HabitReflection(achievement = note)
    if (!note.startsWith(MISSED_NOTE_PREFIX)) return HabitReflection(obstacle = note)
    val saved = runCatching { Json.decodeFromString<MissedReflection>(note.removePrefix(MISSED_NOTE_PREFIX)) }.getOrNull()
    return if (saved == null) HabitReflection(obstacle = note) else HabitReflection(obstacle = saved.obstacle, nextTime = saved.nextTime)
}

fun encodeHabitReflection(
    succeeded: Boolean,
    reflection: HabitReflection,
): String {
    if (succeeded) return reflection.achievement.trim().take(1000)
    var obstacle = reflection.obstacle.trim().take(400)
    var nextTime = reflection.nextTime.trim().take(400)
    if (obstacle.isEmpty() && nextTime.isEmpty()) return ""
    var encoded = MISSED_NOTE_PREFIX + Json.encodeToString(MissedReflection(obstacle, nextTime))
    while (encoded.length > 1000) {
        if (obstacle.length >= nextTime.length && obstacle.isNotEmpty()) {
            obstacle = obstacle.dropLast(1)
        } else {
            nextTime = nextTime.dropLast(1)
        }
        encoded = MISSED_NOTE_PREFIX + Json.encodeToString(MissedReflection(obstacle, nextTime))
    }
    return encoded
}
