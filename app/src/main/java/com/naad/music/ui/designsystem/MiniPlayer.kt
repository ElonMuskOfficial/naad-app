package com.naad.music.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.indicators.ProgressIndicator
import androidx.media3.ui.compose.state.rememberNextButtonState
import androidx.media3.ui.compose.state.rememberPlayPauseButtonState
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.playback.PlayerState

/**
 * The mini player (Figma "Mini player"): a card in Surface Container Highest with `largeIncreased` corners, sitting in a
 * strip of [stripColor] (Surface Container on top of the bottom bar, so the two read as one; Surface beside a rail).
 * - Artwork 48 dp (medium corners), the title in Body Medium Emphasized and all the main artists in Body Small.
 * - A filled 40 dp play / pause button (Primary, On Primary icon) and a Next button.
 * - Material's linear progress indicator along the bottom, with its gap and end dot (the design's progress bar).
 * - Swipe the artwork and title for the next or previous song, in playback order; tap it, or swipe it up, to open the
 *   full player.
 *
 * Built from official parts only: Material [Surface], [FilledIconButton], [IconButton] and [LinearProgressIndicator];
 * Media3's play / pause and next button states and progress state; Compose's pager (in [QueuePager]) and [draggable].
 */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    player: Player,
    state: PlayerState,
    onOpen: () -> Unit,
    onSkipTo: (queueIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    stripColor: Color = MaterialTheme.colorScheme.surfaceContainer,
) {
    val openThresholdPx = with(LocalDensity.current) { OpenDragThreshold.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Surface(modifier = modifier.fillMaxWidth(), color = stripColor) {
        Surface(
            onClick = onOpen,
            modifier = Modifier
                .padding(start = 8.dp, top = 8.dp, end = 8.dp)
                .fillMaxWidth()
                // An upward swipe opens the player; a downward one is ignored.
                .draggable(
                    state = rememberDraggableState { delta -> dragTotal += delta },
                    orientation = Orientation.Vertical,
                    onDragStarted = { dragTotal = 0f },
                    onDragStopped = { velocity -> if (dragTotal < -openThresholdPx || velocity < -OpenFlingVelocity) onOpen() },
                ),
            shape = MaterialTheme.shapes.largeIncreased,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Column(
                Modifier.padding(start = 8.dp, top = 8.dp, end = 4.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QueuePager(state, onSkipTo, Modifier.weight(1f)) { track -> SongPage(track) }
                    PlayPause(player)
                    Next(player)
                }
                ProgressBar(player, Modifier.padding(start = 4.dp, end = 4.dp))
            }
        }
    }
}

/** Artwork, title and artists of one song. */
@Composable
private fun SongPage(track: Track, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(url = track.imageUrl, size = 48.dp, shape = MaterialTheme.shapes.medium)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            // Long titles scroll instead of being cut off; the artists line is cut off with "…".
            Text(
                track.title,
                style = MaterialTheme.typography.bodyMediumEmphasized,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                track.artists,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Media3's play / pause state in Material's filled icon button (40 dp, with the 48 dp touch target Compose adds). */
@OptIn(UnstableApi::class)
@Composable
private fun PlayPause(player: Player) {
    val state = rememberPlayPauseButtonState(player)
    FilledIconButton(onClick = state::onClick, enabled = state.isEnabled) {
        Icon(
            painterResource(if (state.showPlay) R.drawable.ic_play_arrow else R.drawable.ic_pause),
            contentDescription = if (state.showPlay) "Play" else "Pause",
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Next(player: Player) {
    val state = rememberNextButtonState(player)
    IconButton(onClick = state::onClick, enabled = state.isEnabled) {
        Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next")
    }
}

/** Material's linear progress indicator (4 dp, gap and end dot) fed by Media3's progress state, one tick per pixel. */
@OptIn(UnstableApi::class)
@Composable
private fun ProgressBar(player: Player, modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(0) }
    ProgressIndicator(player, totalTickCount = widthPx) {
        LinearProgressIndicator(
            progress = { currentPositionProgress },
            modifier = modifier.fillMaxWidth().onSizeChanged { widthPx = it.width },
        )
    }
}

/** How far up the mini player must be dragged, or how fast flung (px/s), to open the full player. */
private val OpenDragThreshold = 24.dp
private const val OpenFlingVelocity = 1000f
