package com.naad.music.ui.feature.player

import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.TrackOptionsSheet
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.playback.QueueItem
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.designsystem.ListSubheader
import com.naad.music.ui.designsystem.SongListItem
import com.naad.music.ui.designsystem.screenMargin

/**
 * The Queue page (Figma "Now Playing · Queue"), in JioSaavn's sections:
 * - **Now Playing**: the playing song, highlighted;
 * - **Up Next**: the user's own songs after it;
 * - **Autoplay**: the switch with JioSaavn's description, then the songs the radio added. While Shuffle or Repeat is
 *   on the radio doesn't add songs, and the page says so.
 * Songs are listed in the order they will play (shuffled when Shuffle is on). Tap a song to jump to it. Each song's ⋮
 * opens its options with Play Next (moves it up; not while shuffled, as Media3 picks the place) and Remove from Queue; swiping it left or right is a
 * shortcut for the same (a message offers Undo, and removing a radio song tells its station). Songs already played
 * aren't listed.
 */
@Composable
fun QueuePage(container: AppContainer, modifier: Modifier = Modifier, containerColor: Color = MaterialTheme.colorScheme.surface) {
    val player = container.playerConnection
    val state by player.state.collectAsStateWithLifecycle()
    val autoplayOn by container.settings.autoplay.collectAsStateWithLifecycle()
    val snackbars = LocalSnackbars.current
    val actions = rememberTrackActions(container)
    val queue = state.queue
    val current = state.currentIndex
    if (queue.isEmpty() || current !in queue.indices) {
        EmptyMessage("Nothing is queued.", modifier)
        return
    }
    // The songs still to play, in the order they will play (Media3's play order, shuffled when Shuffle is on): the
    // user's own songs first, then from the first Autoplay song on, the radio's.
    val upcoming = state.upcoming.filter { it in queue.indices }
    val firstRadio = upcoming.indexOfFirst { queue[it].autoplay }.takeIf { it >= 0 } ?: upcoming.size
    val upNext = upcoming.take(firstRadio)
    val radio = upcoming.drop(firstRadio)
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
            items(upNext, key = { queue[it].key }) { index ->
                val item = queue[index]
                QueueRow(
                    containerColor = containerColor,
                    actions = actions,
                    item = item,
                    onClick = { player.skipTo(index) },
                    onRemove = { remove(index, item) },
                    onPlayNext = if (state.shuffle || index == upcoming.firstOrNull()) null else ({ player.playQueueItemNext(index) }),
                    modifier = Modifier.animateItem(),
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
        items(radio, key = { queue[it].key }) { index ->
            val item = queue[index]
            QueueRow(
                containerColor = containerColor,
                actions = actions,
                item = item,
                onClick = { player.skipTo(index) },
                onRemove = { remove(index, item) },
                onPlayNext = if (state.shuffle || index == upcoming.firstOrNull()) null else ({ player.playQueueItemNext(index) }),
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

/** A song in Up Next or Autoplay: Material's swipe-to-dismiss around a [SongListItem], with ⋮ for its options. */
@Composable
private fun QueueRow(
    // What the page sits on: rows are opaque (a swiped row uncovers the remove strip), in the same colour.
    containerColor: Color,
    actions: TrackActions,
    item: QueueItem,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onPlayNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // A plain (not saved) state: a saved one would bring back a song restored by Undo in its swiped-away state.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val swipeState = remember(item.key) { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    SwipeToDismissBox(
        state = swipeState,
        modifier = modifier.fillMaxWidth(),
        onDismiss = { onRemove() },
        backgroundContent = { RemoveBackground(swipeState.dismissDirection) },
    ) {
        var menuOpen by remember { mutableStateOf(false) }
        SongListItem(
            item.track,
            onClick = onClick,
            modifier = Modifier.background(containerColor),
            trailing = {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options for ${item.track.title}")
                }
            },
        )
        if (menuOpen) {
            TrackOptionsSheet(item.track, actions, onDismiss = { menuOpen = false }, onRemoveFromQueue = onRemove, onPlayNextInQueue = onPlayNext)
        }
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
