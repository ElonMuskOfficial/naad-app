package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.res.painterResource
import com.naad.music.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions

/**
 * One song. Pass [number] for tracklists (album) to show a track number instead of artwork. The song that is in the
 * player ([LocalNowPlaying]) is marked: equaliser bars over its artwork (or in place of its number), moving while it
 * plays, and a bold title, since the app's accent colour is plain white.
 */
@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: Int? = null,
    actions: TrackActions? = null,
) {
    val nowPlaying = LocalNowPlaying.current
    val isCurrent = nowPlaying.id == track.id
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isCurrent) Modifier.semantics { stateDescription = if (nowPlaying.isPlaying) "Now playing" else "Paused" } else Modifier)
            // 48 dp artwork plus 8 dp above and below: album rows, which show a number instead, keep the same height.
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            // The menu button is 40 dp around a 24 dp glyph, so this end padding puts the glyph on the screen margin.
            .padding(start = screenMargin(), end = if (actions != null) screenMargin() - 16.dp else screenMargin(), top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (number != null) {
            Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                if (isCurrent) {
                    EqualizerBars(playing = nowPlaying.isPlaying)
                } else {
                    Text(
                        text = number.toString(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                Artwork(url = track.imageUrl)
                if (isCurrent) {
                    Box(Modifier.size(48.dp).background(NowPlayingScrim, RoundedCornerShape(6.dp)))
                    EqualizerBars(playing = nowPlaying.isPlaying)
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isCurrent) FontWeight.Bold else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.artists.isNotEmpty() || track.explicit) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.explicit) ExplicitBadge()
                    Text(
                        text = track.artists,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // A row ends with only the ⋮ button: liking is in its sheet and the player, the length in the player.
        if (actions != null) TrackMenu(track, actions)
    }
}

/** The ⋮ button on a song row, opening the song's options sheet. */
@Composable
private fun TrackMenu(track: Track, actions: TrackActions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }, modifier = Modifier.size(40.dp)) {
        Icon(
            painter = painterResource(R.drawable.ic_more_vert),
            contentDescription = "More options for ${track.title}",
            tint = MaterialTheme.colorScheme.onSurface,
        )
    }
    if (open) TrackOptionsSheet(track, actions, onDismiss = { open = false })
}

/** Darkens the artwork under the equaliser so the white bars read on any cover. */
private val NowPlayingScrim = Color.Black.copy(alpha = 0.55f)
