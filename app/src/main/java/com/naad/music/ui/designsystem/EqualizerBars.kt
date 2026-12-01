package com.naad.music.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The now-playing mark: four bars that bounce while the song plays (each at its own pace, so they never move in step)
 * and hold still at uneven heights while it is paused. Compose scales the animation with the system's animation speed
 * setting, so with animations turned off the bars stay still.
 */
@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = Color.White, size: Dp = 20.dp) {
    val heights: List<Float> = if (playing) {
        val transition = rememberInfiniteTransition(label = "equalizer")
        BarTempos.mapIndexed { i, durationMs ->
            transition.animateFloat(
                initialValue = MinHeight,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMs, delayMillis = i * 90, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "bar$i",
            ).value
        }
    } else {
        PausedHeights
    }
    Canvas(modifier.size(size)) {
        val gap = this.size.width / 10f
        val barWidth = (this.size.width - gap * (heights.size - 1)) / heights.size
        heights.forEachIndexed { i, fraction ->
            val barHeight = this.size.height * fraction
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barWidth + gap), this.size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

private const val MinHeight = 0.2f
/** Each bar's up-or-down time in ms; different values keep the bars out of step. */
private val BarTempos = listOf(420, 560, 380, 500)
private val PausedHeights = listOf(0.45f, 0.8f, 0.6f, 0.3f)
