package com.cibi.task.data

import java.time.LocalDate

private const val DAYS_PREFIX = "days:"
private val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** Bit 0 is Monday and bit 6 is Sunday, the same layout habits use. */
fun dayBit(date: LocalDate): Int = 1 shl (date.dayOfWeek.value - 1)

/** Stores chosen weekdays. One day matching the task's own date stays plain "weekly". */
fun weeklyFrequency(
    mask: Int,
    date: LocalDate,
): String =
    when (mask and 127) {
        0, dayBit(date) -> "weekly"
        127 -> "daily"
        else -> "$DAYS_PREFIX${mask and 127}"
    }

/** Which weekdays a repeating task falls on, or null when it isn't weekly. */
fun weeklyDaysMask(
    frequency: String,
    date: LocalDate,
): Int? =
    when {
        frequency == "weekly" -> dayBit(date)
        // Older "weekdays" tasks open in the editor as weekly on Monday to Friday.
        frequency == "weekdays" -> 0b11111
        frequency.startsWith(DAYS_PREFIX) ->
            frequency
                .removePrefix(DAYS_PREFIX)
                .toIntOrNull()
                ?.and(127)
                ?.takeIf { it != 0 }
        else -> null
    }

fun repeatLabel(
    frequency: String,
    date: LocalDate,
): String? =
    when (frequency) {
        "once" -> null
        "daily" -> "Every day"
        "weekdays" -> "Weekdays"
        else ->
            weeklyDaysMask(frequency, date)?.let { mask ->
                val days = dayNames.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
                if (days.size == 1) "Every ${days.single()}" else "${days.size}× a week · ${days.joinToString(", ")}"
            }
    }

fun nextRepeatDate(
    day: LocalDate,
    frequency: String,
): LocalDate? {
    val next = day.plusDays(1)
    return when (frequency) {
        "daily" -> next
        "weekdays" -> generateSequence(next) { it.plusDays(1) }.first { it.dayOfWeek.value <= 5 }
        "weekly" -> day.plusDays(7)
        else -> {
            val mask = weeklyDaysMask(frequency, day) ?: return null
            generateSequence(next) { it.plusDays(1) }.take(7).first { mask and dayBit(it) != 0 }
        }
    }
}
