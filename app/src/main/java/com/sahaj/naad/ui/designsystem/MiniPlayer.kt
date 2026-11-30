package com.sahaj.naad.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.indicators.ProgressIndicator
import androidx.media3.ui.compose.material3.buttons.NextButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.buttons.PreviousButton
import androidx.media3.ui.compose.state.rememberCurrentMediaItemState

/**
 * The mini player, laid out as YouTube Music's: a strip on the navigation bar with the artwork, title, artist and
 * previous / play-pause / next, and a hairline progress line along its bottom edge. Tap it to open the full player.
 *
 * It is assembled from official parts only, because Media3's ready-made MiniController offers no way to change its
 * progress bar (a thick rounded Material bar with an end dot) or its 8 dp inner edges:
 * - a Material [Surface] in the container colour (the same grey as the search bar and the navigation bar);
 * - Media3's [rememberCurrentMediaItemState] for the playing song's title, artist and artwork;
 * - Media3's transport buttons, which read and drive the player themselves;
 * - Media3's [ProgressIndicator] state feeding Material's [LinearProgressIndicator].
 */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(player: Player, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val margin = screenMargin()
    val metadata = rememberCurrentMediaItemState(player).mediaMetadata
    Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column {
            Row(
                // The buttons are 48 dp around 24 dp icons, so the end padding puts the last icon on the margin.
                Modifier.fillMaxWidth().padding(start = margin, end = margin - 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Artwork(url = metadata.artworkUri?.toString())
                Column(Modifier.weight(1f)) {
                    // Long titles scroll instead of being cut off.
                    Text(
                        metadata.title?.toString().orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                    Text(
                        metadata.artist?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                    )
                }
                PreviousButton(player)
                PlayPauseButton(player)
                NextButton(player)
            }
            ProgressLine(player, Modifier.padding(horizontal = margin))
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
