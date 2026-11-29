package com.sahaj.naad.ui.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.buttons.NextButton
import androidx.media3.ui.compose.material3.buttons.PlayPauseButton
import androidx.media3.ui.compose.material3.buttons.PreviousButton
import androidx.media3.ui.compose.material3.buttons.RepeatButton
import androidx.media3.ui.compose.material3.buttons.ShuffleButton
import androidx.media3.ui.compose.material3.indicator.DurationText
import androidx.media3.ui.compose.material3.indicator.PositionText
import androidx.media3.ui.compose.material3.indicator.ProgressSlider
import com.sahaj.naad.AppContainer
import com.sahaj.naad.R
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.Artwork

/**
 * The content of the full player's bottom sheet: artwork, title, a like button, and Media3's own controls
 * (progress slider, times, previous / play-pause / next, shuffle and repeat). Those controls read and drive the
 * player themselves, so there is no seek or button state to keep here. The sheet around it is full screen and
 * supplies dragging down to close and the back gesture.
 */
@OptIn(UnstableApi::class)
@Composable
fun FullPlayerScreen(
    container: AppContainer,
    onCollapse: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val mediaPlayer by container.playerConnection.player.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)

    val track = state.track
    if (track == null) {
        // Nothing left to show (the queue ended or the service stopped): close ourselves.
        LaunchedEffect(Unit) { onCollapse() }
        return
    }

    Column(
        // The sheet's own surface is the background, and it runs under the system bars.
        modifier = Modifier.fillMaxSize().then(modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The sheet is full screen and has no drag handle, so the collapse button is how the player is closed
        // besides dragging down and Back. The row is padded below the status bar; the backdrop is not.
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp)) {
            IconButton(onClick = onCollapse) {
                Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = "Collapse player")
            }
        }
        Spacer(Modifier.weight(1f))

        Artwork(
            url = track.imageUrl,
            modifier = Modifier.fillMaxWidth().padding(horizontal = SideMargin).aspectRatio(1f),
            size = Dp.Unspecified,
            sourcePx = 500,
            shape = RoundedCornerShape(12.dp),
        )

        Spacer(Modifier.height(28.dp))

        Row(
            // The like button's 48 dp touch target holds a 40 dp circle, so the end padding is 4 dp less to put the
            // circle's edge on the margin.
            Modifier.fillMaxWidth().padding(start = SideMargin, end = SideMargin - ButtonTargetInset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                // A long title scrolls instead of being cut off.
                Text(
                    track.title,
                    modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
                Text(
                    track.artists,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(16.dp))
            LikeToggle(liked = actions.isLiked(track), onToggle = { actions.toggleLike(track) })
        }

        Spacer(Modifier.height(24.dp))

        // The slider's track starts about 2 dp inside the slider, so 18 dp puts the track itself on the 20 dp margin.
        ProgressSlider(mediaPlayer, Modifier.padding(horizontal = SideMargin - SliderTrackInset))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SideMargin),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
            PositionText(mediaPlayer, color = timeColor)
            DurationText(mediaPlayer, color = timeColor)
        }

        Spacer(Modifier.height(8.dp))

        Row(
            // Shuffle and repeat are 48 dp buttons around 24 dp icons with a little blank edge, so a 4 dp padding puts
            // the icons' edges close to the 20 dp margin.
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShuffleButton(mediaPlayer)
            PreviousButton(mediaPlayer, Modifier.size(56.dp), iconSize = 36.dp)
            PlayPauseButton(
                mediaPlayer,
                Modifier.size(72.dp),
                iconSize = 40.dp,
                colors = IconButtonDefaults.filledIconButtonColors(),
            )
            NextButton(mediaPlayer, Modifier.size(56.dp), iconSize = 36.dp)
            RepeatButton(mediaPlayer)
        }

        Spacer(Modifier.weight(1f))

        // Opens Up next. With shuffle on the list order isn't the play order, so the label stays generic.
        val nextTitle = if (state.shuffle) null else state.queue.getOrNull(state.currentIndex + 1)?.track?.title
        TextButton(onClick = onOpenQueue, modifier = Modifier.padding(horizontal = SideMargin)) {
            Text(
                if (nextTitle != null) "Up next: $nextTitle" else "Up next",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Material's tonal icon toggle for the like heart. */
@Composable
private fun LikeToggle(liked: Boolean, onToggle: () -> Unit) {
    FilledTonalIconToggleButton(checked = liked, onCheckedChange = { onToggle() }) {
        Icon(
            painter = painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
            contentDescription = if (liked) "Remove from liked songs" else "Add to liked songs",
        )
    }
}

private val SideMargin = 20.dp
private val SliderTrackInset = 2.dp
private val ButtonTargetInset = 4.dp
