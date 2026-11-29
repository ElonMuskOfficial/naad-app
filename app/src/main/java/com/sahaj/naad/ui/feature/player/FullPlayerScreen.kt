package com.sahaj.naad.ui.feature.player

import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.sahaj.naad.AppContainer
import com.sahaj.naad.playback.PlaybackPosition
import com.sahaj.naad.ui.common.formatDuration
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.Artwork
import com.sahaj.naad.ui.designsystem.backdropBrush
import com.sahaj.naad.ui.designsystem.rememberArtworkTint
import com.sahaj.naad.ui.theme.BackdropOverlay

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

    // Layout measured from YouTube Music's player: 20 dp side margins, artwork edge to edge inside them, the
    // title and artist left-aligned, a row of pills, a thin seek bar, then the transport row.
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
                // A long title scrolls, as in YouTube Music and our mini player.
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
            // Icon only, at the right end of the title row: the right edge sits on the same 20 dp margin as the
            // artwork, the seek bar and the repeat button, instead of leaving the right side of the screen empty.
            LikeCircle(liked = actions.isLiked(track), onToggle = { actions.toggleLike(track) })
        }

        Spacer(Modifier.height(32.dp))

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
            modifier = Modifier.padding(horizontal = SideMargin - SeekDotSize / 2),
            // YouTube Music's seek bar is a flat 4 dp line, white where played and translucent white after, with no thumb
            // at rest; a small dot only shows while you drag. Material 3's default is a thick bar and a tall thumb.
            thumb = { SeekDot(visible = dragging != null) },
            track = { SeekTrack(it) },
        )
        Row(
            // The slider is 48 dp tall for touch, so pull the times up under the thin bar as YouTube Music has them.
            Modifier.fillMaxWidth().padding(horizontal = SideMargin).offset(y = (-10).dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val timeStyle = MaterialTheme.typography.bodySmall
            val timeColor = MaterialTheme.colorScheme.onSurfaceVariant
            Text(formatDuration((shownMs / 1000).toInt()), style = timeStyle, color = timeColor)
            Text(formatDuration((durationMs / 1000).toInt()), style = timeStyle, color = timeColor)
        }

        Spacer(Modifier.height(4.dp))

        // Shuffle and repeat sit at the margins (icon edge on the 20 dp line); the buttons are 48 dp, so 8 dp in.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleIcon(
                icon = R.drawable.ic_shuffle,
                description = "Shuffle",
                stateText = if (state.shuffle) "On" else "Off",
                active = state.shuffle,
                onClick = player::toggleShuffle,
            )
            IconButton(onClick = player::previous, modifier = Modifier.size(56.dp)) {
                Icon(painterResource(R.drawable.ic_skip_previous), contentDescription = "Previous", modifier = Modifier.size(36.dp))
            }
            FilledIconButton(onClick = player::togglePlayPause, modifier = Modifier.size(72.dp)) {
                Icon(
                    painter = painterResource(if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = player::next, enabled = state.hasNext, modifier = Modifier.size(56.dp)) {
                Icon(painterResource(R.drawable.ic_skip_next), contentDescription = "Next", modifier = Modifier.size(36.dp))
            }
            ToggleIcon(
                icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) R.drawable.ic_repeat_one else R.drawable.ic_repeat,
                description = "Repeat",
                stateText = when (state.repeatMode) {
                    Player.REPEAT_MODE_ALL -> "All songs"
                    Player.REPEAT_MODE_ONE -> "One song"
                    else -> "Off"
                },
                active = state.repeatMode != Player.REPEAT_MODE_OFF,
                onClick = player::cycleRepeat,
            )
        }

        Spacer(Modifier.weight(1f))

        // The bottom of YouTube Music's player: a handle and the next song's title; tap to open Up next.
        // With shuffle on the list order isn't the play order, so the label stays generic.
        val nextTitle = if (state.shuffle) null else state.queue.getOrNull(state.currentIndex + 1)?.track?.title
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenQueue)
                .padding(top = 12.dp, bottom = 20.dp, start = SideMargin, end = SideMargin),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(width = 40.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = BackdropOverlay.Handle), CircleShape))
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

/** A round, translucent button like YouTube Music's pills (the on-surface colour at 9% over the backdrop). */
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

@Composable
private fun ToggleIcon(@DrawableRes icon: Int, description: String, stateText: String, active: Boolean, onClick: () -> Unit) {
    // The state is announced ("Shuffle, On") and also shown without relying on colour alone: an active icon is
    // brighter and has a dot under it.
    IconButton(onClick = onClick, modifier = Modifier.semantics { stateDescription = stateText }) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(icon),
                contentDescription = description,
                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (active) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 8.dp)
                        .size(4.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
    }
}

private val SideMargin = 20.dp
private val SeekDotSize = 12.dp
private val SeekTrackHeight = 4.dp

@Composable
private fun SeekDot(visible: Boolean) {
    // Always the same size so the slider's layout doesn't shift when the dot appears.
    Box(
        Modifier
            .size(SeekDotSize)
            .background(if (visible) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape),
    )
}

/** The Slider already insets the track by half the dot, so the dot's centre is on the end of the played part. */
@Composable
private fun SeekTrack(state: SliderState) {
    val fraction = state.coercedValueAsFraction
    Box(
        Modifier
            .fillMaxWidth()
            .height(SeekTrackHeight)
            .clip(CircleShape)
            // YouTube Music draws the unplayed part as white at about 18% over the backdrop.
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = BackdropOverlay.Track)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}
