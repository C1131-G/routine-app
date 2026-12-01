@file:Suppress("ktlint:standard:function-naming")
@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.cibi.task.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

// Building blocks shared by the task and habit sheets, so both read as one design:
// one question per step, large type, choices as cards, and a summary in plain words.

/**
 * A bottom sheet that walks through [steps] pages. The header holds Cancel/Back and the
 * step count, a bar shows progress, and one primary button moves forward.
 *
 * The sheet keeps one fixed height for every step and pins the button to its bottom, so
 * nothing jumps when the step changes or the keyboard opens. The sheet's own window insets
 * already make room for the keyboard; adding imePadding on top of that resized it twice.
 */
@Composable
fun StepSheet(
    title: String,
    step: Int,
    steps: Int,
    onStep: (Int) -> Unit,
    onDismiss: () -> Unit,
    nextEnabled: Boolean,
    finishLabel: String,
    onFinish: () -> Unit,
    content: @Composable ColumnScope.(Int) -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Apple.colors.groupedBackground) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f).padding(horizontal = Apple.gutter)) {
            SheetHeader(
                leading = if (step == 0) "Cancel" else "Back",
                onLeading = { if (step == 0) onDismiss() else onStep(step - 1) },
                title = title,
                trailing = "${step + 1} of $steps",
            )
            StepBar(step, steps)
            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = { slideAlong(forward = targetState > initialState) },
                label = "sheetStep",
                modifier = Modifier.weight(1f),
            ) { shown ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                ) { content(shown) }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                onClick = { if (step < steps - 1) onStep(step + 1) else onFinish() },
                enabled = nextEnabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (step < steps - 1) "Continue" else finishLabel) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/**
 * A single-page sheet for editing. The header carries the actions as icons:
 * close on the left, delete (when offered) and save on the right.
 */
@Composable
fun EditSheet(
    title: String,
    saveEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)? = null,
    deleteDescription: String = "Delete",
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = Apple.colors.groupedBackground) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Apple.gutter),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Apple.colors.secondaryLabel)
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
                Row(modifier = Modifier.align(Alignment.CenterEnd)) {
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = deleteDescription, tint = Apple.colors.red)
                        }
                    }
                    IconButton(onClick = onSave, enabled = saveEnabled) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = "Save",
                            tint = if (saveEnabled) MaterialTheme.colorScheme.primary else Apple.colors.tertiaryLabel,
                        )
                    }
                }
            }
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Step sheet header: Cancel or Back on the left, the title, and the step count on the right. */
@Composable
private fun SheetHeader(
    leading: String,
    onLeading: () -> Unit,
    title: String,
    trailing: String,
) {
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        TextButton(onClick = onLeading, modifier = Modifier.align(Alignment.CenterStart)) {
            Text(leading, fontWeight = FontWeight.Normal)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
        Text(
            trailing,
            style = MaterialTheme.typography.bodyMedium,
            color = Apple.colors.secondaryLabel,
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp),
        )
    }
}

@Composable
private fun StepBar(
    step: Int,
    steps: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(steps) { index ->
            val fill by animateColorAsState(
                if (index <= step) MaterialTheme.colorScheme.primary else Apple.colors.fill,
                Apple.settle(),
                label = "stepFill",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(fill),
            )
        }
    }
}

/** The question a step asks, in large type, with an optional line of help under it. */
@Composable
fun StepQuestion(
    text: String,
    help: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel)
    }
}

/** A borderless, large title field on a card, like a note title, focused when the sheet opens. */
@Composable
fun BigTitleField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    autoFocus: Boolean,
    onDone: () -> Unit = {},
) {
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { focus.requestFocus() }
    val style = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    InsetGroup {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = style,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(horizontal = 18.dp, vertical = 18.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = Apple.colors.tertiaryLabel))
                    inner()
                }
            },
        )
    }
}

/**
 * A choice shown as a card: icon, title and a short explanation. Selected cards get an accent
 * outline and a check, so the current answer is obvious at a glance.
 */
@Composable
fun OptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val haptics = LocalHapticFeedback.current
    val outline by animateColorAsState(if (selected) tint else Color.Transparent, Apple.settle(), label = "optionOutline")
    Surface(
        selected = selected,
        onClick = {
            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onClick()
        },
        shape = RoundedCornerShape(18.dp),
        color = Apple.colors.cell,
        modifier = modifier.heightIn(min = 64.dp).border(2.dp, outline, RoundedCornerShape(18.dp)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)),
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Apple.colors.secondaryLabel)
                }
            }
            if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/** Small tappable suggestions that fill a field in one tap. */
@Composable
fun QuickChips(
    options: List<String>,
    selected: String?,
    onPick: (String) -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option -> ChoicePill(option, selected = option == selected, onClick = { onPick(option) }) }
    }
}

/** A plain-words recap card shown on the last step. */
@Composable
fun SummaryCard(
    headline: String,
    lines: List<String>,
) {
    InsetGroup {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(headline, style = MaterialTheme.typography.titleMedium)
            lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Apple.colors.secondaryLabel) }
        }
    }
}

/** Opens the system date picker directly, so a card can act as the trigger. */
fun showDatePicker(
    context: Context,
    date: LocalDate,
    maxDate: LocalDate? = null,
    onDateSelected: (LocalDate) -> Unit,
) {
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
}

/** Opens the system time picker directly. */
fun showTimePicker(
    context: Context,
    time: LocalTime?,
    onTimeSelected: (LocalTime) -> Unit,
) {
    val initial = time ?: LocalTime.now()
    TimePickerDialog(
        context,
        android.R.style.Theme_DeviceDefault_Dialog_Alert,
        { _, hour, minute -> onTimeSelected(LocalTime.of(hour, minute)) },
        initial.hour,
        initial.minute,
        DateFormat.is24HourFormat(context),
    ).show()
}
