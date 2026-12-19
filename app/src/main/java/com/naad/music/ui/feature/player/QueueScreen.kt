package com.naad.music.ui.feature.player

import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.res.painterResource
import com.naad.music.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import com.naad.music.ui.common.formatDuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.playback.QueueItem
import com.naad.music.playback.dragTargetIndex
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.screenMargin

// Every row is the same height (dragging to reorder counts rows by it): two lines of title and the artist line fit.
private val RowHeight = 72.dp

/**
 * The Up next list, in a bottom sheet (which closes it): tap a song to jump to it, drag the handle to reorder, swipe
 * it left or right to remove it (a message offers Undo). The playing song can't be swiped away.
 * With shuffle on, the list shows queue order, not the shuffled playback order.
 */
@Composable
fun QueueScreen(container: AppContainer, modifier: Modifier = Modifier) {
    val player = container.playerConnection
    val state by player.state.collectAsStateWithLifecycle()
    val queue = state.queue
    val rowHeightPx = with(LocalDensity.current) { RowHeight.toPx() }
    val drag = remember { DragState() }
    val snackbars = LocalSnackbars.current
    val removeWithUndo: (Int, QueueItem) -> Unit = { index, item ->
        // Removing a song autoplay added tells its station to pick fewer like it (Undo puts the song back, not the hint).
        if (item.autoplay) player.radioFeedback(item.track.id, like = false)
        player.removeQueueItem(index)
        snackbars?.showWithAction("Removed \u201c${item.track.title}\u201d", "Undo") {
            player.insertQueueItem(index, item.track)
        }
    }

    val autoplay by container.settings.autoplay.collectAsStateWithLifecycle()

    Column(modifier.fillMaxSize()) {
        // The sheet's drag handle above already has its own 22 dp of space below it, so no top padding here.
        Row(
            Modifier.fillMaxWidth().padding(start = screenMargin(), end = screenMargin(), bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Up next", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            // As in YouTube Music: the autoplay switch sits at the top of the queue. The whole label and switch toggle it.
            Row(
                Modifier.toggleable(value = autoplay, role = Role.Switch, onValueChange = container.settings::setAutoplay),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Autoplay", style = MaterialTheme.typography.labelLarge)
                Switch(checked = autoplay, onCheckedChange = null)
            }
        }
        if (state.shuffle) {
            Text(
                "Shuffle is on: songs play in a shuffled order.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = screenMargin(), vertical = 4.dp),
            )
        }
        if (queue.isEmpty()) {
            EmptyMessage("Nothing is queued.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(queue, key = { _, item -> item.key }) { index, item ->
                QueueRow(
                    item = item,
                    index = index,
                    count = queue.size,
                    isCurrent = index == state.currentIndex,
                    rowHeightPx = rowHeightPx,
                    drag = drag,
                    // Tapping the playing song does nothing (jumping to it would restart it); a swipe on that row, which
                    // can't be swiped away, would otherwise count as such a tap.
                    onClick = { if (index != state.currentIndex) player.skipTo(index) },
                    onRemove = { removeWithUndo(index, item) },
                    onMove = player::moveQueueItem,
                    // Other rows slide aside as one is dragged; the dragged row follows the finger
                    // through its own offset, so it must not also run the placement animation.
                    modifier = if (drag.key == item.key) Modifier else Modifier.animateItem(),
                )
            }
        }
    }
}

/** Which row is being dragged, where it started, and how far the finger has moved. */
private class DragState {
    var key by mutableStateOf<String?>(null)
    var startIndex by mutableIntStateOf(0)

    /** Where the player's queue currently has the dragged song; moves are issued one slot at a time. */
    var logicalIndex by mutableIntStateOf(0)
    var totalDrag by mutableFloatStateOf(0f)
}

@Composable
private fun QueueRow(
    item: QueueItem,
    index: Int,
    count: Int,
    isCurrent: Boolean,
    rowHeightPx: Float,
    drag: DragState,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDragging = drag.key == item.key
    val latestIndex by rememberUpdatedState(index)
    val latestCount by rememberUpdatedState(count)
    // A plain (not saved) state: the list keeps saved state by song key, so a saved one would bring back a song
    // restored by Undo in its swiped-away state.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState = remember(item.key) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }

    // Material's swipe-to-dismiss: the row follows the finger either way and uncovers a darker strip with a trash
    // icon on that side; a completed swipe removes the song. The reorder handle consumes its own drags first.
    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                // The row is laid out at its list position; while dragged it is drawn where the finger
                // is, however far the list has caught up. Correct whatever the lag between the two.
                translationY = if (isDragging) (drag.startIndex - index) * rowHeightPx + drag.totalDrag else 0f
            },
        gesturesEnabled = !isCurrent && !isDragging,
        onDismiss = { onRemove() },
        backgroundContent = { RemoveBackground(swipeState.dismissDirection) },
    ) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            // The playing row is lighter, a dragged one lighter still. Other rows take the sheet's own colour, so
            // the swipe background stays hidden until uncovered.
            .background(
                when {
                    isDragging -> MaterialTheme.colorScheme.primaryContainer
                    isCurrent -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .clickable(onClick = onClick)
            // The reorder handle is a 48 dp box around a 24 dp icon with a blank edge, so the end padding is small to
            // put the icon's edge on the same screen margin as the artwork on the other side.
            .padding(start = screenMargin(), end = screenMargin() - 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(url = item.track.imageUrl)
        Column(Modifier.weight(1f)) {
            // Up to two lines of title, then the artists and the length; songs autoplay added say so first.
            Text(
                item.track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    "Autoplay".takeIf { item.autoplay },
                    item.track.artists.ifEmpty { null },
                    item.track.durationSec.takeIf { it > 0 }?.let(::formatDuration),
                ).joinToString(" \u2022 "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .size(48.dp)
                .pointerInput(item.key) {
                    detectDragGestures(
                        onDragStart = {
                            drag.key = item.key
                            drag.startIndex = latestIndex
                            drag.logicalIndex = latestIndex
                            drag.totalDrag = 0f
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            drag.totalDrag += amount.y
                            val target = dragTargetIndex(drag.startIndex, drag.totalDrag, rowHeightPx, latestCount)
                            if (target != drag.logicalIndex) {
                                onMove(drag.logicalIndex, target)
                                drag.logicalIndex = target
                            }
                        },
                        onDragEnd = { drag.key = null },
                        onDragCancel = { drag.key = null },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_drag_handle),
                contentDescription = "Drag to reorder",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alpha(0.9f),
            )
        }
    }
    }
}

/**
 * What a swiped row uncovers: a darker strip with the trash icon at the uncovered edge (the start when swiping
 * right, the end when swiping left). Nothing shows while the row is at rest.
 */
@Composable
private fun RowScope.RemoveBackground(direction: SwipeToDismissBoxValue) {
    if (direction == SwipeToDismissBoxValue.Settled) return
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(horizontal = 24.dp),
        contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
    }
}
