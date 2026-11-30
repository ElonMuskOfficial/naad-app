package com.sahaj.naad.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.indicators.ProgressIndicator
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import com.sahaj.naad.model.Track
import com.sahaj.naad.playback.PlayerState

/**
 * The mini player, with YouTube Music's layout and gestures (observed on its app): a strip on the navigation bar with
 * the artwork, title and artist, a play / pause button, and a hairline progress line along its bottom edge.
 * - Swipe the artwork and title left or right for the next or previous song, in playback order. They follow the
 *   finger and snap back if let go early; the first and last songs don't go further. Landing on a song plays it.
 * - Tap it, or swipe it up, to open the full player. Swiping down does nothing.
 * - Previous and next are left to the full player, the notification and the lock screen.
 *
 * Built from official parts only: a Material [Surface] in the container colour, Compose's [HorizontalPager] for the
 * song pages, Compose's [draggable] for the swipe up, Media3's [PlayPauseButton], and Media3's [ProgressIndicator]
 * state feeding Material's [LinearProgressIndicator].
 */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    player: Player,
    state: PlayerState,
    onOpen: () -> Unit,
    onSkipTo: (queueIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = screenMargin()
    val openThresholdPx = with(LocalDensity.current) { OpenDragThreshold.toPx() }
    var dragTotal by remember { mutableFloatStateOf(0f) }
    Surface(
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            // An upward swipe opens the player; a downward one is ignored, as in YouTube Music.
            .draggable(
                state = rememberDraggableState { delta -> dragTotal += delta },
                orientation = Orientation.Vertical,
                onDragStarted = { dragTotal = 0f },
                onDragStopped = { velocity -> if (dragTotal < -openThresholdPx || velocity < -OpenFlingVelocity) onOpen() },
            ),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            Row(
                // The play / pause button is 48 dp around a 24 dp icon, so the end padding puts its icon on the margin.
                Modifier.fillMaxWidth().padding(end = margin - 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SongPager(state, onSkipTo, startPadding = margin, modifier = Modifier.weight(1f))
                PlayPauseButton(player)
            }
            ProgressLine(player, Modifier.padding(horizontal = margin))
        }
    }
}

/**
 * The swipeable part: one page per song, in playback order. A swipe that settles on another song plays it; when the
 * song changes any other way (it ended, or was chosen elsewhere), the pager moves to it.
 */
@Composable
private fun SongPager(
    state: PlayerState,
    onSkipTo: (Int) -> Unit,
    startPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val order = state.playOrder
    val currentPage = order.indexOf(state.currentIndex).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = currentPage) { order.size }
    val latestOrder by rememberUpdatedState(order)
    val latestCurrent by rememberUpdatedState(state.currentIndex)
    val latestSkip by rememberUpdatedState(onSkipTo)

    // The player moved on (a song ended, or one was picked in the queue): follow it.
    LaunchedEffect(currentPage, order.size) {
        if (pagerState.currentPage != currentPage && !pagerState.isScrollInProgress) pagerState.animateScrollToPage(currentPage)
    }
    // The user swiped to another song: play it.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val index = latestOrder.getOrNull(page) ?: return@collect
            if (index != latestCurrent) latestSkip(index)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        key = { page -> state.queue.getOrNull(order.getOrNull(page) ?: -1)?.key ?: page },
    ) { page ->
        val track = state.queue.getOrNull(order.getOrNull(page) ?: -1)?.track
        if (track != null) SongPage(track, Modifier.padding(start = startPadding, top = 8.dp, bottom = 8.dp))
    }
}

/** Artwork, title and artist of one song. */
@Composable
private fun SongPage(track: Track, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(url = track.imageUrl)
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            // Long titles scroll instead of being cut off.
            Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.basicMarquee())
            // The artist line stays still and is cut off, as in YouTube Music; only the title scrolls.
            Text(
                track.artists,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * YouTube Music's progress line, measured from that app: about 1 dp high on the strip's bottom edge, between the
 * screen margins, solid white for the played part and white at 20% for the rest, with square ends. Material's
 * linear progress indicator with its expressive extras (the gap and the end dot) turned off.
 */
@OptIn(UnstableApi::class)
@Composable
private fun ProgressLine(player: Player, modifier: Modifier = Modifier) {
    // Media3 updates the progress once per pixel of the line, so it moves smoothly without wasted updates.
    var widthPx by remember { mutableIntStateOf(0) }
    ProgressIndicator(player, totalTickCount = widthPx) {
        LinearProgressIndicator(
            progress = { currentPositionProgress },
            modifier = modifier.fillMaxWidth().height(1.dp).onSizeChanged { widthPx = it.width },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** How far up the mini player must be dragged, or how fast flung (px/s), to open the full player. */
private val OpenDragThreshold = 24.dp
private const val OpenFlingVelocity = 1000f
