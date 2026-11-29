package com.sahaj.naad.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Makes a full-screen overlay behave like a bottom sheet: dragging down moves it with the finger, and letting
 * go past 120 dp (or with a downward fling) calls [onDismiss]; otherwise it springs back. [onSwipeUp], when
 * given, fires for an upward drag of 80 dp or an upward fling (the player uses it to open Up next).
 *
 * Children that scroll or drag (the queue list, the seek bar) get the touch first, so this only reacts to
 * drags that start on plain areas. After a dismiss the offset is left where it is, so the exit animation
 * carries on from the finger instead of jumping back.
 *
 * The pointer handler is placed before the `graphicsLayer`, so touch positions stay in the sheet's resting
 * coordinates and the velocity isn't distorted by the sheet's own movement.
 */
@Composable
fun Modifier.sheetSwipe(onDismiss: () -> Unit, onSwipeUp: (() -> Unit)? = null): Modifier {
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val density = LocalDensity.current
    val dismissDistance = with(density) { 120.dp.toPx() }
    val upDistance = with(density) { 80.dp.toPx() }
    val flingSpeed = with(density) { 600.dp.toPx() } // px per second
    return this
        .pointerInput(Unit) {
            val tracker = VelocityTracker()
            var total = 0f
            detectVerticalDragGestures(
                onDragStart = {
                    tracker.resetTracking()
                    total = 0f
                },
                onVerticalDrag = { change, amount ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    total += amount
                    scope.launch { offset.snapTo((offset.value + amount).coerceAtLeast(0f)) }
                },
                onDragEnd = {
                    val velocity = tracker.calculateVelocity().y
                    when {
                        offset.value > dismissDistance || velocity > flingSpeed -> currentOnDismiss()
                        total < -upDistance || velocity < -flingSpeed -> {
                            currentOnSwipeUp?.invoke()
                            scope.launch { offset.animateTo(0f) }
                        }
                        else -> scope.launch { offset.animateTo(0f) }
                    }
                },
                onDragCancel = { scope.launch { offset.animateTo(0f) } },
            )
        }
        .graphicsLayer { translationY = offset.value }
}
