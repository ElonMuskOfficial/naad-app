package com.sahaj.naad.ui.feature.player

import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sahaj.naad.AppContainer
import com.sahaj.naad.playback.QueueItem
import com.sahaj.naad.playback.dragTargetIndex
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.LocalSnackbars
import com.sahaj.naad.ui.designsystem.Artwork

private val RowHeight = 64.dp

/**
 * The Up next list: tap a song to jump to it, drag the handle to reorder, swipe a row left or press the cross
 * to remove it (a message offers Undo).
 * With shuffle on, the list shows queue order, not the shuffled playback order.
 */
@Composable
fun QueueScreen(container: AppContainer, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val player = container.playerConnection
    val state by player.state.collectAsStateWithLifecycle()
    val queue = state.queue
    val rowHeightPx = with(LocalDensity.current) { RowHeight.toPx() }
    val drag = remember { DragState() }
    val snackbars = LocalSnackbars.current
    // A song put back by Undo needs a fresh list key. It is the same song, so it has the same QueueItem.key, and
    // the list would give the new row the swipe state the removed one was left in ("dismissed"), which removes it
    // again at once. Counting the restores per song makes each restored row a new item with a clean state.
    val restores = remember { mutableStateMapOf<String, Int>() }
    val removeWithUndo: (Int, QueueItem) -> Unit = { index, item ->
        player.removeQueueItem(index)
        snackbars?.showWithAction("Removed \u201c${item.track.title}\u201d", "Undo") {
            restores[item.key] = (restores[item.key] ?: 0) + 1
            player.insertQueueItem(index, item.track)
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = "Close queue")
            }
            Text("Up next", style = MaterialTheme.typography.titleLarge)
        }
        if (state.shuffle) {
            Text(
                "Shuffle is on: songs play in a shuffled order.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (queue.isEmpty()) {
            EmptyMessage("Nothing is queued.")
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(queue, key = { _, item -> "${item.key}~${restores[item.key] ?: 0}" }) { index, item ->
                val dismissState = rememberSwipeToDismissBoxState()
                val isDragged = drag.key == item.key
                SwipeToDismissBox(
                    state = dismissState,
                    // Left only, and not while a row is being dragged to reorder.
                    enableDismissFromStartToEnd = false,
                    gesturesEnabled = drag.key == null,
                    backgroundContent = {
                        if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) SwipeRemoveBackground()
                    },
                    onDismiss = { removeWithUndo(index, item) },
                    // Other rows slide aside as one is dragged; the dragged row follows the finger
                    // through its own offset, so it must not also run the placement animation. The lift
                    // (zIndex) is on the list item itself so the dragged row draws over its neighbours.
                    modifier = (if (isDragged) Modifier else Modifier.animateItem()).zIndex(if (isDragged) 1f else 0f),
                ) {
                    QueueRow(
                        item = item,
                        index = index,
                        count = queue.size,
                        isCurrent = index == state.currentIndex,
                        rowHeightPx = rowHeightPx,
                        drag = drag,
                        onClick = { player.skipTo(index) },
                        onRemove = { removeWithUndo(index, item) },
                        onMove = player::moveQueueItem,
                    )
                }
            }
        }
    }
}

/** What a row reveals as it is swiped away. */
@Composable
private fun SwipeRemoveBackground() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceBright).padding(end = 24.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Icon(painterResource(R.drawable.ic_close), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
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

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(RowHeight)
            // Dragging the handle is the only way to reorder by touch; give screen readers the same moves.
            .semantics {
                customActions = buildList {
                    if (latestIndex > 0) add(CustomAccessibilityAction("Move up") { onMove(latestIndex, latestIndex - 1); true })
                    if (latestIndex < latestCount - 1) {
                        add(CustomAccessibilityAction("Move down") { onMove(latestIndex, latestIndex + 1); true })
                    }
                    add(CustomAccessibilityAction("Remove from queue") { onRemove(); true })
                }
            }
            .graphicsLayer {
                // The row is laid out at its list position; while dragged it is drawn where the finger
                // is, however far the list has caught up. Correct whatever the lag between the two.
                translationY = if (isDragging) (drag.startIndex - index) * rowHeightPx + drag.totalDrag else 0f
            }
            // YouTube Music: the playing row is a lighter row (#2B2B2B), not coloured text; a dragged one is lighter still.
            .background(
                when {
                    isDragging -> MaterialTheme.colorScheme.primaryContainer
                    isCurrent -> MaterialTheme.colorScheme.surfaceContainerHighest
                    // Opaque, so the swipe background only shows once the row has moved.
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(url = item.track.imageUrl)
        Column(Modifier.weight(1f)) {
            Text(
                item.track.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.track.artists,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = "Remove ${item.track.title} from the queue",
                tint = MaterialTheme.colorScheme.onSurface,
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
                painterResource(R.drawable.ic_menu),
                contentDescription = "Drag to reorder",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alpha(0.9f),
            )
        }
    }
}
