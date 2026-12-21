package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions

/**
 * One song (the approved design's list row): 56 dp artwork with small corners, or the track number for an album's
 * tracklist ([number]); the title in Body Large Emphasized and all the main artists in Body Medium; and ⋮ for the
 * song's options sheet. At least 72 dp tall, sized by its text otherwise.
 *
 * The song in the player ([LocalNowPlaying]) is Material's selected list item: a Secondary Container background with
 * large corners, inset 4 dp from both screen edges. Every row keeps that inset, with 4 dp less inner padding, so the
 * content sits on the same keylines whether a row is highlighted or not. In a tracklist the number gives way to the
 * equaliser bars, which move while the song plays.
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
    val margin = screenMargin()
    ListItem(
        selected = isCurrent,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RowInset)
            .heightIn(min = 72.dp)
            .then(if (isCurrent) Modifier.semantics { stateDescription = if (nowPlaying.isPlaying) "Now playing" else "Paused" } else Modifier),
        leadingContent = {
            // Material's list item puts 12 dp after the leading content; the design has 16.
            Box(Modifier.padding(end = 4.dp)) {
                if (number != null) {
                    Box(Modifier.width(NumberWidth), contentAlignment = Alignment.Center) {
                        if (isCurrent) {
                            EqualizerBars(playing = nowPlaying.isPlaying, color = LocalContentColor.current, size = 24.dp)
                        } else {
                            Text(
                                number.toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    Artwork(url = track.imageUrl, size = 56.dp, shape = MaterialTheme.shapes.small)
                }
            }
        },
        supportingContent = if (track.artists.isNotEmpty() || track.explicit) {
            {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (track.explicit) ExplicitBadge()
                    Text(
                        track.artists,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            null
        },
        // A row ends with only the ⋮ button: liking is in its sheet and the player, the length in the player.
        trailingContent = actions?.let { { TrackMenu(track, it) } },
        colors = ListItemDefaults.colors(
            containerColor = Color.Transparent,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            trailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedLeadingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedSupportingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            selectedTrailingContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        // Content on the screen margin; the ⋮ button's 48 dp target ends 4 dp from the edge, under the top bar's ⋮.
        contentPadding = PaddingValues(
            start = margin - RowInset,
            end = if (actions != null) 0.dp else margin - RowInset,
            top = 8.dp,
            bottom = 8.dp,
        ),
    ) {
        Text(
            track.title,
            style = MaterialTheme.typography.bodyLargeEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The ⋮ button on a song row, opening the song's options sheet. */
@Composable
private fun TrackMenu(track: Track, actions: TrackActions) {
    var open by remember { mutableStateOf(false) }
    IconButton(onClick = { open = true }) {
        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options for ${track.title}")
    }
    if (open) TrackOptionsSheet(track, actions, onDismiss = { open = false })
}

/** How far a row's (highlight) background stays from the screen edges. */
private val RowInset = 4.dp

/** The track number's column in a tracklist: the number is centred 28 dp from the screen edge, the title at 56 dp. */
private val NumberWidth = 24.dp
