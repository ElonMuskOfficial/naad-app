package com.sahaj.naad.ui.designsystem

import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sahaj.naad.playback.PlayerState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * YouTube Music's mini player: a rounded card (the surfaceContainerHigh role, measured as #232323) floating above the navigation bar, with 8 dp on each
 * side, a thin progress line along its bottom edge, and a title that scrolls when it doesn't fit.
 * Tap it, or swipe it up, to open the player; swipe it left for the next song and right for the previous one.
 * [progress] returns 0..1 and is read per frame.
 */
@Composable
fun MiniPlayer(
    state: PlayerState,
    progress: () -> Float,
    onClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = state.track ?: return

    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnNext by rememberUpdatedState(onNext)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentHasNext by rememberUpdatedState(state.hasNext)

    Surface(
        onClick = onClick,
        modifier = modifier
            .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
            .fillMaxWidth()
            // The swipes have no visible control for "previous", so offer both as accessibility actions
            // (TalkBack's actions menu), merged into the card's own node so they sit next to its click.
            .semantics(mergeDescendants = true) {
                customActions = listOf(
                    CustomAccessibilityAction("Next song") {
                        if (currentHasNext) currentOnNext()
                        currentHasNext
                    },
                    CustomAccessibilityAction("Previous song") {
                        currentOnPrevious()
                        true
                    },
                )
            }
            // Before the graphicsLayer, so the touch coordinates aren't shifted by the card's own movement.
            .pointerInput(Unit) {
                var totalX = 0f
                var totalY = 0f
                detectDragGestures(
                    onDragStart = {
                        totalX = 0f
                        totalY = 0f
                    },
                    onDrag = { change, amount ->
                        change.consume()
                        totalX += amount.x
                        totalY += amount.y
                        // The card follows the finger sideways, at reduced speed so it feels weighted.
                        if (abs(totalX) > abs(totalY)) scope.launch { offsetX.snapTo(totalX * 0.5f) }
                    },
                    onDragEnd = {
                        when {
                            abs(totalY) > abs(totalX) && totalY < -threshold -> currentOnClick()
                            abs(totalX) > abs(totalY) && totalX < -threshold -> if (currentHasNext) currentOnNext()
                            abs(totalX) > abs(totalY) && totalX > threshold -> currentOnPrevious()
                        }
                        scope.launch { offsetX.animateTo(0f) }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                )
            }
            .graphicsLayer { translationX = offsetX.value },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column {
            Row(
                // Artwork on the same 16 dp line as the lists (8 dp margin + 8 dp padding).
                modifier = Modifier.padding(start = 8.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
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
                        painter = painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(28.dp),
                    )
                }
                IconButton(onClick = onNext, enabled = state.hasNext) {
                    Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next", modifier = Modifier.size(28.dp))
                }
            }
            ProgressLine(isPlaying = state.isPlaying, trackId = track.id, readProgress = progress)
        }
    }
}

/**
 * The progress line along the card's bottom edge, inset from its rounded corners as in YouTube Music. While
 * playing it re-reads the position every display frame, so it moves smoothly; paused, twice a second (to catch
 * seeks made elsewhere). It only runs while the app is on screen, and the value is read in the draw phase so
 * nothing recomposes per frame.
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
            .padding(horizontal = 12.dp)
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
