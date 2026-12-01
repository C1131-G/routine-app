@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.cibi.task.data.HabitCheckin
import com.cibi.task.data.HabitEntity
import com.cibi.task.data.isHabitScheduled
import java.time.LocalDate
import java.time.format.DateTimeFormatter

// Vivid colours that read well on light and dark cards.
private val habitPalette =
    listOf(
        Color(0xFF5E5CE6),
        Color(0xFF30B0C7),
        Color(0xFFFF375F),
        Color(0xFFFF9F0A),
        Color(0xFF34C759),
        Color(0xFF0A84FF),
        Color(0xFFAF52DE),
    )

/**
 * Each habit gets its own colour, picked from its name, so the list is easy to scan and the
 * preview while creating a habit shows the colour it will keep.
 */
fun habitAccent(title: String): Color = habitPalette[Math.floorMod(title.trim().lowercase().hashCode(), habitPalette.size)]

/** A rounded tile with the habit's kind icon in its colour. */
@Composable
fun HabitIconTile(
    quit: Boolean,
    accent: Color,
    size: Int = 44,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(size.dp)
                .clip(RoundedCornerShape((size * 0.32f).dp))
                .background(accent.copy(alpha = 0.16f)),
    ) {
        Icon(
            if (quit) Icons.Rounded.Block else Icons.AutoMirrored.Rounded.TrendingUp,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size((size * 0.5f).dp),
        )
    }
}

/** The last seven days as dots: filled with a tick when done, a cross for a miss, faint when not scheduled. */
@Composable
fun WeekDots(
    habit: HabitEntity,
    checkins: List<HabitCheckin>,
    today: LocalDate,
    accent: Color,
) {
    val days = (6L downTo 0L).map { today.minusDays(it) }
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        days.forEach { day ->
            val entry = checkins.firstOrNull { it.habitId == habit.id && it.checkinDate == day.toString() }
            val scheduled = isHabitScheduled(habit, day)
            val label =
                day.format(DateTimeFormatter.ofPattern("EEEE")) +
                    when {
                        entry?.succeeded == true -> ": done"
                        entry?.succeeded == false -> ": missed"
                        !scheduled -> ": rest day"
                        else -> ": no check-in"
                    }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clearAndSetSemantics { contentDescription = label },
            ) {
                Text(
                    day.format(DateTimeFormatter.ofPattern("EEEEE")),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day == today) accent else Apple.colors.secondaryLabel,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    entry?.succeeded == true -> accent
                                    entry?.succeeded == false -> Apple.colors.orange.copy(alpha = 0.18f)
                                    !scheduled -> Color.Transparent
                                    else -> Apple.colors.fill
                                },
                            ).then(
                                if (day == today && entry == null && scheduled) {
                                    Modifier.border(1.5.dp, accent, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    when {
                        entry?.succeeded == true ->
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        entry?.succeeded == false ->
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = null,
                                tint = Apple.colors.orange,
                                modifier = Modifier.size(14.dp),
                            )
                        !scheduled -> Text("–", style = MaterialTheme.typography.labelSmall, color = Apple.colors.tertiaryLabel)
                    }
                }
            }
        }
    }
}
