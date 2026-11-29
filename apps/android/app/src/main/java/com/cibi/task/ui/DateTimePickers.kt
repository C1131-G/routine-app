@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun CalendarPickerButton(
    date: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    label: String = date.format(DateTimeFormatter.ofPattern("d MMM yyyy")),
    maxDate: LocalDate? = null,
) {
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            DatePickerDialog(
                context,
                android.R.style.Theme_DeviceDefault_Dialog_Alert,
                { _, year, month, day -> onDateSelected(LocalDate.of(year, month + 1, day)) },
                date.year,
                date.monthValue - 1,
                date.dayOfMonth,
            ).apply {
                if (maxDate != null) {
                    datePicker.maxDate = maxDate
                        .plusDays(1)
                        .atStartOfDay(ZoneId.systemDefault())
                        .toInstant()
                        .toEpochMilli() - 1
                }
            }.show()
        },
        modifier = modifier,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.DateRange, contentDescription = null)
            Text(label)
        }
    }
}

@Composable
fun ClockPickerButton(
    time: LocalTime?,
    onTimeSelected: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    val displayFormat = DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a")
    OutlinedButton(
        onClick = {
            val initial = time ?: LocalTime.now()
            TimePickerDialog(
                context,
                android.R.style.Theme_DeviceDefault_Dialog_Alert,
                { _, hour, minute -> onTimeSelected(LocalTime.of(hour, minute)) },
                initial.hour,
                initial.minute,
                is24Hour,
            ).show()
        },
        modifier = modifier,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.AccessTime, contentDescription = null)
            Text(time?.format(displayFormat) ?: "Set time")
        }
    }
}
