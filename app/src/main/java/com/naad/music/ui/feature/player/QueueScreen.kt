package com.naad.music.ui.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.playback.QueueItem
import com.naad.music.playback.dragTargetIndex
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.designsystem.ListSubheader
import com.naad.music.ui.designsystem.SongListItem
import com.naad.music.ui.designsystem.screenMargin

/**
 * The Queue page (Figma "Now Playing · Queue"), in JioSaavn's sections:
 * - **Now Playing**: the playing song, highlighted;
 * - **Up Next**: the user's own songs after it, each with a drag handle to reorder;
 * - **Autoplay**: the switch with JioSaavn's description, then the songs the radio added (no drag handle: they are
 *   suggestions). While Shuffle or Repeat is on the radio doesn't add songs, and the page says so.
 * Tap a song to jump to it; swipe it left or right to remove it (a message offers Undo, and removing a radio song
 * tells its station). Songs already played aren't listed.
 */
@Composable
fun QueuePage(container: AppContainer, modifier: Modifier = Modifier, containerColor: Color = MaterialTheme.colorScheme.surface) {
    val player = container.playerConnection
    val state by player.state.collectAsStateWithLifecycle()
    val autoplayOn by container.settings.autoplay.collectAsStateWithLifecycle()
    val snackbars = LocalSnackbars.current
    val queue = state.queue
    val current = state.currentIndex
    if (queue.isEmpty() || current !in queue.indices) {
        EmptyMessage("Nothing is queued.", modifier)
        return
    }
    val after = (current + 1 until queue.size)
    val upNext = after.filter { !queue[it].autoplay }
    val radio = after.filter { queue[it].autoplay }
    val drag = remember { DragState() }
    // Every row has the same layout, so one measured height tells where a dragged row lands, at any font size.
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val remove: (Int, QueueItem) -> Unit = { index, item ->
        if (item.autoplay) player.radioFeedback(item.track.id, like = false)
        player.removeQueueItem(index)
        snackbars?.showWithAction("Removed \u201c${item.track.title}\u201d", "Undo") { player.insertQueueItem(index, item) }
    }

    LazyColumn(modifier.fillMaxSize()) {
        item(key = "now-header") { ListSubheader("Now Playing") }
        item(key = "now") {
            SongListItem(
                queue[current].track,
                onClick = null,
                highlighted = true,
                trailing = {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_graphic_eq), contentDescription = "Playing", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                },
            )
        }
        if (upNext.isNotEmpty()) {
            item(key = "up-next-header") { ListSubheader("Up Next") }
            itemsIndexed(upNext, key = { _, index -> queue[index].key }) { position, index ->
                val item = queue[index]
                QueueRow(
                    containerColor = containerColor,
                    item = item,
                    position = position,
                    count = upNext.size,
                    drag = drag,
                    rowHeightPx = rowHeightPx,
                    onMeasured = { rowHeightPx = it },
                    onClick = { player.skipTo(index) },
                    onRemove = { remove(index, item) },
                    // Positions are within Up Next; the player moves by queue index.
                    onMove = { from, to -> player.moveQueueItem(upNext[from], upNext[to]) },
                    modifier = if (drag.key == item.key) Modifier else Modifier.animateItem(),
                )
            }
        }
        item(key = "autoplay-header") {
            AutoplayHeader(
                on = autoplayOn,
                paused = state.shuffle || state.repeatMode != Player.REPEAT_MODE_OFF,
                onToggle = container.settings::setAutoplay,
            )
        }
        itemsIndexed(radio, key = { _, index -> queue[index].key }) { _, index ->
            val item = queue[index]
            QueueRow(
                containerColor = containerColor,
                item = item,
                position = 0,
                count = 0,
                drag = null,
                rowHeightPx = rowHeightPx,
                onMeasured = {},
                onClick = { player.skipTo(index) },
                onRemove = { remove(index, item) },
                onMove = { _, _ -> },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

/** "Autoplay" with its switch and JioSaavn's description; the whole row toggles it. */
@Composable
private fun AutoplayHeader(on: Boolean, paused: Boolean, onToggle: (Boolean) -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onToggle)
            .padding(start = margin, end = margin, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Autoplay", style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                // JioSaavn's own description; the note when the radio can't run.
                if (paused) "Autoplay is paused while Shuffle or Repeat is on."
                else "Non-stop tunes! Continue playing similar songs when your queue ends.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

/** Which row is being dragged, where it started, and how far the finger has moved. */
private class DragState {
    var key by mutableStateOf<String?>(null)
    var startPosition by mutableIntStateOf(0)

    /** Where the queue currently has the dragged song (within Up Next); moves are issued one slot at a time. */
    var logicalPosition by mutableIntStateOf(0)
    var totalDrag by mutableFloatStateOf(0f)
}

/**
 * A song in Up Next or Autoplay: Material's swipe-to-dismiss around a [SongListItem]. Up Next rows ([drag] not null)
 * have a drag handle to reorder them.
 */
@Composable
private fun QueueRow(
    // What the page sits on: rows are opaque (a swiped row uncovers the remove strip), in the same colour.
    containerColor: Color,
    item: QueueItem,
    position: Int,
    count: Int,
    drag: DragState?,
    rowHeightPx: Float,
    onMeasured: (Float) -> Unit,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDragging = drag != null && drag.key == item.key
    val latestPosition by rememberUpdatedState(position)
    val latestCount by rememberUpdatedState(count)
    // A plain (not saved) state: a saved one would bring back a song restored by Undo in its swiped-away state.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState = remember(item.key) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }

    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onMeasured(it.height.toFloat()) }
            .zIndex(if (isDragging) 1f else 0f)
            .graphicsLayer {
                // Laid out at its list position; while dragged it is drawn where the finger is.
                translationY = if (isDragging && drag != null) (drag.startPosition - position) * rowHeightPx + drag.totalDrag else 0f
            },
        gesturesEnabled = !isDragging,
        onDismiss = { onRemove() },
        backgroundContent = { RemoveBackground(swipeState.dismissDirection) },
    ) {
        SongListItem(
            item.track,
            onClick = onClick,
            modifier = Modifier.background(
                if (isDragging) MaterialTheme.colorScheme.surfaceContainerHighest else containerColor,
            ),
            trailing = if (drag == null) null else ({
                Box(
                    Modifier
                        .size(48.dp)
                        .pointerInput(item.key) {
                            detectDragGestures(
                                onDragStart = {
                                    drag.key = item.key
                                    drag.startPosition = latestPosition
                                    drag.logicalPosition = latestPosition
                                    drag.totalDrag = 0f
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    drag.totalDrag += amount.y
                                    val target = dragTargetIndex(drag.startPosition, drag.totalDrag, rowHeightPx, latestCount)
                                    if (target != drag.logicalPosition) {
                                        onMove(drag.logicalPosition, target)
                                        drag.logicalPosition = target
                                    }
                                },
                                onDragEnd = { drag.key = null },
                                onDragCancel = { drag.key = null },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_drag_handle), contentDescription = "Drag to reorder", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }),
        )
    }
}

/** What a swiped row uncovers: a darker strip with the trash icon at the uncovered edge. */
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
