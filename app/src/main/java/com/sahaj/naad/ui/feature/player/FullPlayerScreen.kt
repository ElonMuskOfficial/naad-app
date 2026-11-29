package com.sahaj.naad.ui.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.sahaj.naad.AppContainer
import com.sahaj.naad.playback.PlaybackPosition
import com.sahaj.naad.ui.common.formatDuration
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.Artwork
import com.sahaj.naad.ui.designsystem.LikeButton
import com.sahaj.naad.ui.designsystem.PlayerIcons

/** The expanded player: big artwork, seek bar, transport, shuffle/repeat and a like button. */
@Composable
fun FullPlayerScreen(
    container: AppContainer,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = container.playerConnection
    val state by player.state.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)

    val track = state.track
    if (track == null) {
        // Nothing left to show (the queue ended or the service stopped): close ourselves.
        LaunchedEffect(Unit) { onCollapse() }
        return
    }

    val position by remember(player) { player.positionUpdates() }
        .collectAsStateWithLifecycle(initialValue = PlaybackPosition(0L, track.durationSec * 1000L))
    // While the thumb is being dragged the slider shows the drag position, not the player's.
    var dragging by remember { mutableStateOf<Float?>(null) }
    val durationMs = position.durationMs.coerceAtLeast(0L)
    val shownMs = dragging ?: position.positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat()

    // The slider state owns the thumb. rememberSliderState only reads its start value once, so the
    // player's position has to be pushed into it (except while the user is dragging).
    val sliderState = rememberSliderState(trackRange = 0f..durationMs.coerceAtLeast(1L).toFloat())
    LaunchedEffect(shownMs, dragging == null) {
        if (dragging == null) sliderState.value = shownMs
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth()) {
            IconButton(onClick = onCollapse) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Collapse player")
            }
        }

        Spacer(Modifier.weight(1f))

        Artwork(
            url = track.imageUrl,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            size = Dp.Unspecified,
            sourcePx = 500,
            shape = RoundedCornerShape(16.dp),
        )

        Spacer(Modifier.height(24.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artists,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LikeButton(liked = actions.isLiked(track), onToggle = { actions.toggleLike(track) }, buttonSize = 48.dp)
        }

        Spacer(Modifier.height(8.dp))

        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                dragging = it
            },
            onValueChangeFinished = {
                dragging?.let { player.seekTo(it.toLong()) }
                dragging = null
            },
            enabled = durationMs > 0,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val timeStyle = MaterialTheme.typography.bodySmall
            Text(formatDuration((shownMs / 1000).toInt()), style = timeStyle)
            Text(formatDuration((durationMs / 1000).toInt()), style = timeStyle)
        }

        Spacer(Modifier.height(16.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleIcon(PlayerIcons.Shuffle, "Shuffle", active = state.shuffle, onClick = player::toggleShuffle)
            IconButton(onClick = player::previous, modifier = Modifier.size(56.dp)) {
                Icon(PlayerIcons.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(36.dp))
            }
            FilledIconButton(onClick = player::togglePlayPause, modifier = Modifier.size(72.dp)) {
                Icon(
                    imageVector = if (state.isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = player::next, enabled = state.hasNext, modifier = Modifier.size(56.dp)) {
                Icon(PlayerIcons.SkipNext, contentDescription = "Next", modifier = Modifier.size(36.dp))
            }
            ToggleIcon(
                icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) PlayerIcons.RepeatOne else PlayerIcons.Repeat,
                description = when (state.repeatMode) {
                    Player.REPEAT_MODE_ALL -> "Repeat all"
                    Player.REPEAT_MODE_ONE -> "Repeat one"
                    else -> "Repeat off"
                },
                active = state.repeatMode != Player.REPEAT_MODE_OFF,
                onClick = player::cycleRepeat,
            )
        }

        Spacer(Modifier.weight(1f))

        TextButton(onClick = onOpenQueue) {
            Icon(PlayerIcons.Queue, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Up next")
        }
    }
}

@Composable
private fun ToggleIcon(icon: ImageVector, description: String, active: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
