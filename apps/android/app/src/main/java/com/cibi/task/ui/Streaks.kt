@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cibi.task.data.HabitProgress
import com.cibi.task.data.habitMilestones
import kotlinx.coroutines.delay

/** Height of the floating tab bar, so scrolling content can end clear of it. */
val LocalBottomBarInset = compositionLocalOf { 0.dp }

/** The last item of every scrolling screen: room to scroll past the floating tab bar. */
@Composable
fun BottomBarSpacer() = Spacer(Modifier.height(32.dp + LocalBottomBarInset.current))

/** A flame with the streak count, Duolingo style. Gray when the streak is zero. */
@Composable
fun StreakFlame(
    count: Int,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) {
    val tint by animateColorAsState(
        if (count > 0) Apple.colors.orange else Apple.colors.tertiaryLabel,
        Apple.settle(),
        label = "flame",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.clearAndSetSemantics { contentDescription = "$count day streak" },
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = tint, modifier = Modifier.size(size))
        AnimatedCount(count, style, tint, fontWeight = FontWeight.Bold)
    }
}

/**
 * Capsule for an outcome ("Done", "Not done"). Unselected it is a quiet gray capsule with a
 * plain label, so its meaning is readable; selected it fills with its color.
 */
@Composable
fun OutcomePill(
    text: String,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(if (selected) tint else Apple.colors.fill, Apple.settle(), label = "outcomeFill")
    val content by animateColorAsState(
        if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
        Apple.settle(),
        label = "outcomeText",
    )
    Surface(
        selected = selected,
        onClick = {
            haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            onClick()
        },
        modifier = modifier.heightIn(min = 40.dp).scale(if (pressed) 0.96f else 1f),
        shape = CircleShape,
        color = background,
        contentColor = content,
        interactionSource = interaction,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/**
 * The "not done" control on a row: just a cross. Quiet gray until tapped, then an orange
 * filled circle, so it reads as an outcome without a label competing with the title.
 */
@Composable
fun NotDoneButton(
    selected: Boolean,
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val pop = rememberPop(selected)
    val fill by animateColorAsState(if (selected) Apple.colors.orange else Color.Transparent, Apple.settle(), label = "notDoneFill")
    val cross by animateColorAsState(if (selected) Color.White else Apple.colors.tertiaryLabel, Apple.settle(), label = "notDoneCross")
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(48.dp)
                .selectable(
                    selected = selected,
                    role = Role.Checkbox,
                    interactionSource = null,
                    indication = null,
                    onClick = {
                        haptics.performHapticFeedback(if (selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                        onClick()
                    },
                ).semantics { contentDescription = description },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .size(28.dp)
                    .scale(pop)
                    .clip(CircleShape)
                    .background(fill),
        ) {
            Icon(Icons.Rounded.Close, contentDescription = null, tint = cross, modifier = Modifier.size(18.dp))
        }
    }
}

/** Shown only when the same item changed on two devices: the one sync case a person must decide. */
@Composable
fun ConflictDialog(
    itemName: String,
    onKeepLocal: () -> Unit,
    onUseCloud: () -> Unit,
    onLater: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("Changed on another device", style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                "\"$itemName\" was edited here and somewhere else before they synced. Which version do you want to keep?",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = { TextButton(onClick = onKeepLocal) { Text("Keep this phone's") } },
        dismissButton = { TextButton(onClick = onUseCloud) { Text("Use the cloud version", fontWeight = FontWeight.Normal) } },
    )
}

/**
 * The full-screen streak moment after a check-in, like Duolingo's: a flame that springs in,
 * the count rolling up from yesterday's number, and the week so far.
 */
@Composable
fun StreakCelebration(
    habitTitle: String,
    progress: HabitProgress,
    week: List<Boolean?>,
    todayIndex: Int,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val flameScale = remember { Animatable(0.2f) }
    val shownCount = remember { Animatable((progress.streak - 1).coerceAtLeast(0).toFloat()) }
    LaunchedEffect(Unit) {
        flameScale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(Unit) {
        delay(350)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        shownCount.animateTo(progress.streak.toFloat(), spring(stiffness = Spring.StiffnessVeryLow))
    }
    val milestone = progress.streak in habitMilestones && progress.streak > 1
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
            ) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = Apple.colors.orange,
                    modifier = Modifier.size(132.dp).scale(flameScale.value),
                )
                Text(
                    shownCount.value.toInt().toString(),
                    fontSize = 88.sp,
                    lineHeight = 92.sp,
                    fontWeight = FontWeight.Black,
                    color = Apple.colors.orange,
                    modifier = Modifier.semantics { contentDescription = "${progress.streak} day streak" },
                )
                Text(
                    "day streak!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Apple.colors.orange,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    habitTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Apple.colors.secondaryLabel,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                WeekStrip(week, todayIndex)
                Spacer(Modifier.height(24.dp))
                Text(
                    when {
                        progress.streak == 1 -> "You started a streak. Come back tomorrow to keep it alive."
                        milestone -> "You reached ${progress.streak} days. Next goal: ${progress.next}."
                        else -> "${progress.daysToNext} more to reach ${progress.next}. Keep it going tomorrow."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(36.dp))
                PrimaryButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), color = Apple.colors.orange) { Text("Continue") }
            }
        }
    }
}

/** Mon–Sun with done days as orange checks and today ringed. */
@Composable
private fun WeekStrip(
    week: List<Boolean?>,
    todayIndex: Int,
) {
    val letters = listOf("M", "T", "W", "T", "F", "S", "S")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        letters.forEachIndexed { index, letter ->
            val done = week.getOrNull(index) == true
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    letter,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (index == todayIndex) Apple.colors.orange else Apple.colors.secondaryLabel,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (done) Apple.colors.orange else Apple.colors.fill)
                            .then(if (index == todayIndex && !done) Modifier.border(2.dp, Apple.colors.orange, CircleShape) else Modifier),
                ) {
                    if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/**
 * Floating "glass" tab bar in the 2026 style: a capsule that hovers above content, with a
 * lens that glides to the selected tab.
 */
@Composable
fun GlassTabBar(
    titles: List<String>,
    icons: List<ImageVector>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val dark = Apple.colors.groupedBackground == Color.Black
    Surface(
        modifier =
            modifier
                .shadow(18.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.18f))
                .border(0.5.dp, if (dark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.7f), CircleShape),
        shape = CircleShape,
        color = Apple.colors.cell.copy(alpha = if (dark) 0.86f else 0.9f),
    ) {
        BoxWithConstraints(modifier = Modifier.padding(5.dp).height(58.dp)) {
            val itemWidth = maxWidth / titles.size
            val lensOffset by animateDpAsState(
                itemWidth * selected,
                spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                label = "tabLens",
            )
            Box(
                Modifier
                    .offset(x = lensOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            )
            Row(modifier = Modifier.fillMaxSize()) {
                titles.forEachIndexed { index, title ->
                    val isSelected = index == selected
                    val tint by animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary else Apple.colors.secondaryLabel,
                        Apple.settle(),
                        label = "tabTint",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Tab,
                                    interactionSource = null,
                                    indication = null,
                                    onClick = {
                                        if (!isSelected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        onSelect(index)
                                    },
                                ),
                    ) {
                        Icon(icons[index], contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        Text(
                            title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
