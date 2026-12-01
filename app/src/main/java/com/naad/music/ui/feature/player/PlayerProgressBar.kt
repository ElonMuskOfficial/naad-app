package com.naad.music.ui.feature.player

import androidx.annotation.OptIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.indicators.ProgressIndicator

/**
 * The full player's seek bar, styled like YouTube Music's: a thin line with no thumb, white for the played part and
 * grey for the rest, the played part showing from the very start. While a finger is on it the line grows thicker, so
 * it is clear a seek is under way; the seek happens when the finger lifts. Tapping anywhere jumps there.
 *
 * Position tracking and seeking are Media3's own ([ProgressIndicator]), the same ones its `ProgressSlider` uses; only
 * the drawing and the touch handling are ours. (Material 3's slider, under `ProgressSlider`, leaves a gap either side
 * of its thumb, which hid the first several seconds of progress.)
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerProgressBar(player: Player?, modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(0) }
    // One position update per pixel of bar is all that can be seen, so Media3 ticks no faster than that.
    ProgressIndicator(player, totalTickCount = widthPx) {
        // Media3 makes a new progress state for each player, and the app gets a new player (a new controller) every
        // time it reconnects, e.g. after coming back from the background. Keying the touch handler on this state
        // restarts it with each new one, so a seek always reaches the current controller, never a released one.
        val progress = this
        var seeking by remember { mutableStateOf(false) }
        var seekFraction by remember { mutableFloatStateOf(0f) }
        val fraction = (if (seeking) seekFraction else currentPositionProgress).coerceIn(0f, 1f)
        val thickness by animateDpAsState(if (seeking) SeekingThickness else IdleThickness, label = "seek bar thickness")
        val played = MaterialTheme.colorScheme.onSurface
        val rest = played.copy(alpha = 0.24f)

        Box(
            modifier
                .fillMaxWidth()
                .height(TouchHeight)
                .onSizeChanged { widthPx = it.width }
                .semantics {
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                    if (progress.changingProgressEnabled) {
                        setProgress { target ->
                            progress.updateCurrentPositionProgress(target.coerceIn(0f, 1f))
                            true
                        }
                    }
                }
                .pointerInput(progress) {
                    fun fractionAt(x: Float) = if (size.width > 0) (x / size.width).coerceIn(0f, 1f) else 0f
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (!progress.changingProgressEnabled) return@awaitEachGesture
                        down.consume()
                        seeking = true
                        seekFraction = fractionAt(down.position.x)
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                change.consume()
                                if (!change.pressed) {
                                    // Lifted: seek to where the finger was. A gesture taken away from us (break) doesn't.
                                    progress.updateCurrentPositionProgress(seekFraction)
                                    break
                                }
                                seekFraction = fractionAt(change.position.x)
                            }
                        } finally {
                            seeking = false
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxWidth().height(thickness)) {
                val radius = CornerRadius(size.height / 2f)
                drawRoundRect(color = rest, size = size, cornerRadius = radius)
                val playedWidth = size.width * fraction
                if (playedWidth > 0f) {
                    drawRoundRect(color = played, size = Size(playedWidth, size.height), cornerRadius = radius)
                }
            }
        }
    }
}

// Measured from YouTube Music's player: a 4 dp line that grows to about 10 dp while seeking.
private val IdleThickness = 4.dp
private val SeekingThickness = 10.dp

/**
 * The bar's touch area, taller than the line so it is easy to grab. Kept at 22 dp rather than the usual 48 dp so the
 * times sit as close under the line as YouTube Music's do; the bar spans the full width, so it is still easy to hit.
 */
private val TouchHeight = 22.dp
