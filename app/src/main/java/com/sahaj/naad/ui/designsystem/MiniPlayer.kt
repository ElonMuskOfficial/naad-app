package com.sahaj.naad.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sahaj.naad.playback.PlayerState
import kotlinx.coroutines.delay

/**
 * Docked above the bottom navigation while something is loaded in the player. Tap to expand.
 * Like YouTube Music, a thin line along the bottom edge shows playback progress, and a title that
 * doesn't fit scrolls instead of being cut off. [progress] returns 0..1 and is read per frame.
 */
@Composable
fun MiniPlayer(
    state: PlayerState,
    progress: () -> Float,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.track ?: return
    // The same grey as the navigation bar below it, like YouTube Music: one continuous surface.
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Artwork(url = track.imageUrl)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE),
                    )
                    Text(
                        text = track.artists,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onTogglePlayPause) {
                    Icon(
                        imageVector = if (state.isPlaying) PlayerIcons.Pause else PlayerIcons.Play,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(onClick = onNext, enabled = state.hasNext) {
                    Icon(PlayerIcons.SkipNext, contentDescription = "Next", modifier = Modifier.size(28.dp))
                }
            }
            ProgressLine(isPlaying = state.isPlaying, trackId = track.id, readProgress = progress)
        }
    }
}

/**
 * The 2dp progress line. While playing it re-reads the position every display frame, so it moves
 * smoothly; paused, twice a second (to catch seeks made elsewhere). It only runs while the app is on
 * screen, and the value is read in the draw phase so nothing recomposes per frame.
 */
@Composable
private fun ProgressLine(isPlaying: Boolean, trackId: String, readProgress: () -> Float) {
    var progress by remember(trackId) { mutableFloatStateOf(readProgress()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(isPlaying, trackId, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                progress = readProgress()
                if (isPlaying) withFrameNanos { } else delay(PAUSED_POLL_MS)
            }
        }
    }

    val played = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .fillMaxWidth()
            .height(PROGRESS_LINE_HEIGHT)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .drawBehind {
                drawRect(played, size = Size(size.width * progress.coerceIn(0f, 1f), size.height))
            },
    )
}

private const val PAUSED_POLL_MS = 500L

/** YouTube Music's line is about 3 px at 420 dpi, i.e. 1 dp. */
private val PROGRESS_LINE_HEIGHT = 1.dp
