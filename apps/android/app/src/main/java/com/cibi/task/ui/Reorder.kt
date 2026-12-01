@file:Suppress("ktlint:standard:function-naming")

package com.cibi.task.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * A column whose rows can be dragged into a new order by their handle. The row follows the
 * finger 1:1; neighbours swap as soon as it passes their middle, with a light tick each time.
 * The new order is handed back once, when the finger lifts.
 */
@Composable
fun <T> ReorderColumn(
    items: List<T>,
    itemKey: (T) -> Any,
    onDrop: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    divider: @Composable () -> Unit = {},
    row: @Composable (item: T, handle: Modifier, dragging: Boolean) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var order by remember(items) { mutableStateOf(items) }
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    val lifted = Apple.colors.cell
    Column(modifier) {
        order.forEachIndexed { index, item ->
            val itemId = itemKey(item)
            key(itemId) {
                if (index > 0) divider()
                val dragging = draggingKey == itemId
                val handle =
                    Modifier.pointerInput(itemId) {
                        detectDragGestures(
                            onDragStart = {
                                draggingKey = itemId
                                offset = 0f
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            },
                            onDragEnd = {
                                draggingKey = null
                                offset = 0f
                                onDrop(order)
                            },
                            onDragCancel = {
                                draggingKey = null
                                offset = 0f
                            },
                            onDrag = { change, amount ->
                                change.consume()
                                offset += amount.y
                                val at = order.indexOfFirst { itemKey(it) == itemId }
                                val below = order.getOrNull(at + 1)?.let { heights[itemKey(it)] }
                                val above = order.getOrNull(at - 1)?.let { heights[itemKey(it)] }
                                if (below != null && offset > below / 2f) {
                                    order = order.toMutableList().apply { add(at + 1, removeAt(at)) }
                                    offset -= below
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                } else if (above != null && offset < -above / 2f) {
                                    order = order.toMutableList().apply { add(at - 1, removeAt(at)) }
                                    offset += above
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                }
                            },
                        )
                    }
                Box(
                    modifier =
                        Modifier
                            .onSizeChanged { heights[itemId] = it.height }
                            .zIndex(if (dragging) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (dragging) offset else 0f
                                val lift = if (dragging) 1.02f else 1f
                                scaleX = lift
                                scaleY = lift
                                shadowElevation = if (dragging) 12.dp.toPx() else 0f
                            }.background(if (dragging) lifted else Color.Transparent),
                ) {
                    row(item, handle, dragging)
                }
            }
        }
    }
}

/** The ≡ grip a row is dragged by. */
@Composable
fun DragGrip(
    handle: Modifier,
    description: String,
) {
    Box(contentAlignment = Alignment.Center, modifier = handle.size(48.dp)) {
        Icon(Icons.Rounded.DragHandle, contentDescription = description, tint = Apple.colors.tertiaryLabel)
    }
}
