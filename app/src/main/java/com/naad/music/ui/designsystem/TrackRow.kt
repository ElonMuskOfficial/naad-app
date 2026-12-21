package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions

/**
 * One song with its ⋮ options sheet, as a [ListRow]: 56 dp artwork, or the track number for an album's tracklist
 * ([number]); the title and all the main artists. The song in the player ([LocalNowPlaying]) is the selected row; in a
 * tracklist its number gives way to the playing mark (Material's "graphic_eq" symbol). [onRemove] adds "Remove from
 * Playlist" to the sheet (the user's own playlists). Without [actions] the row has no ⋮.
 */
@Composable
fun TrackRow(
    track: Track,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: Int? = null,
    actions: TrackActions? = null,
    onRemove: (() -> Unit)? = null,
) {
    val nowPlaying = LocalNowPlaying.current
    val isCurrent = nowPlaying.id == track.id
    ListRow(
        title = track.title,
        onClick = onClick,
        selected = isCurrent,
        subtitle = track.artists.ifEmpty { null },
        explicit = track.explicit,
        modifier = modifier.then(
            if (isCurrent) Modifier.semantics { stateDescription = if (nowPlaying.isPlaying) "Now playing" else "Paused" } else Modifier,
        ),
        leading = {
            if (number != null) {
                // The number's column: the number centred 28 dp from the screen edge, the title at 56 dp.
                Box(Modifier.width(NumberWidth), contentAlignment = Alignment.Center) {
                    if (isCurrent) {
                        // The playing song's mark: Material's "graphic_eq" symbol, static, as in the queue.
                        Icon(painterResource(R.drawable.ic_graphic_eq), contentDescription = null)
                    } else {
                        Text(number.toString(), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
            } else {
                Artwork(url = track.imageUrl, size = ListArtworkSize, shape = MaterialTheme.shapes.small)
            }
        },
        // A row ends with only the ⋮ button: liking is in its sheet and the player, the length in the player.
        trailing = actions?.let { { TrackMenu(track, it, onRemove) } },
    )
}

/** The ⋮ button on a song row, opening the song's options sheet. */
@Composable
private fun TrackMenu(track: Track, actions: TrackActions, onRemove: (() -> Unit)?) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options for ${track.title}")
    }
    if (open) TrackOptionsSheet(track, actions, onDismiss = { open = false }, onRemoveFromPlaylist = onRemove)
}

/** The track number's column in a tracklist. */
private val NumberWidth = 24.dp
