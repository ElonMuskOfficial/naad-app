package com.sahaj.naad.ui.feature.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.sahaj.naad.ui.designsystem.backdropBrush
import com.sahaj.naad.ui.designsystem.rememberArtworkTint
import com.sahaj.naad.ui.theme.BackdropOverlay

/**
 * The expanded player: artwork, title, a like button, and Media3's own controls (progress slider, times,
 * previous / play-pause / next, shuffle and repeat). Those controls read and drive the player themselves, so
 * there is no seek or button state to keep here.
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

    val tint = rememberArtworkTint(track.imageUrl, neutral = MaterialTheme.colorScheme.surfaceContainerLow)
    Column(
        // The background comes first so it also fills the area under the system bars.
        modifier = Modifier.fillMaxSize().background(backdropBrush(tint)).then(modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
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
            Modifier.fillMaxWidth().padding(horizontal = SideMargin),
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
            LikeCircle(liked = actions.isLiked(track), onToggle = { actions.toggleLike(track) })
        }

        Spacer(Modifier.height(24.dp))

        ProgressSlider(mediaPlayer, Modifier.padding(horizontal = 8.dp))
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
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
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

        // A handle and the next song's title; tap to open Up next. With shuffle on the list order isn't the
        // play order, so the label stays generic.
        val nextTitle = if (state.shuffle) null else state.queue.getOrNull(state.currentIndex + 1)?.track?.title
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenQueue)
                .padding(top = 12.dp, bottom = 20.dp, start = SideMargin, end = SideMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(width = 40.dp, height = 4.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = BackdropOverlay.Handle), CircleShape),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                nextTitle ?: "Up next",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A round, translucent button (the on-surface colour at 9% over the backdrop) with the like heart. */
@Composable
private fun LikeCircle(liked: Boolean, onToggle: () -> Unit) {
    Surface(
        onClick = onToggle,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = BackdropOverlay.Chip),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                contentDescription = if (liked) "Remove from liked songs" else "Add to liked songs",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private val SideMargin = 20.dp
