@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cibi.task.data.ReviewSchedule
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private fun needsNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

/** Settings for when the daily and weekly reviews open and remind. */
@Composable
fun ReviewSettingsSection() {
    val context = LocalContext.current
    var schedule by remember { mutableStateOf(ReviewSchedule.load(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val update: (ReviewSchedule) -> Unit = { next ->
        if ((next.dailyOn || next.weeklyOn) && needsNotificationPermission(context)) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        schedule = next
        ReviewSchedule.save(context, next)
    }
    SectionHeader("Reviews")
    InsetGroup {
        ToggleRow("Daily review", schedule.dailyOn) { update(schedule.copy(dailyOn = it)) }
        Reveal(schedule.dailyOn) {
            Column {
                CellDivider()
                CellRow {
                    Text("Time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    ClockPickerButton(time = schedule.dailyTime, onTimeSelected = { update(schedule.copy(dailyTime = it)) })
                }
            }
        }
        CellDivider()
        ToggleRow("Weekly review", schedule.weeklyOn) { update(schedule.copy(weeklyOn = it)) }
        Reveal(schedule.weeklyOn) {
            Column {
                CellDivider()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        ChoicePill(
                            text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            selected = schedule.weeklyDay == day,
                            onClick = { update(schedule.copy(weeklyDay = day)) },
                        )
                    }
                }
                CellDivider()
                CellRow {
                    Text("Time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    ClockPickerButton(time = schedule.weeklyTime, onTimeSelected = { update(schedule.copy(weeklyTime = it)) })
                }
            }
        }
    }
    SectionFooter(
        "Reviews open at these times. A reminder only comes when there is something to review: " +
            "a day with no tasks, or one you've already reviewed, stays quiet.",
    )
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    CellRow(onClick = { onChange(!checked) }) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors =
                SwitchDefaults.colors(
                    checkedTrackColor = Apple.colors.green,
                    checkedThumbColor = Color.White,
                    checkedBorderColor = Color.Transparent,
                    uncheckedTrackColor = Apple.colors.fill,
                    uncheckedBorderColor = Color.Transparent,
                    uncheckedThumbColor = Color.White,
                ),
        )
    }
}
