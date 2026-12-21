package com.naad.music.ui.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.model.Track

/**
 * A song as a [ListRow]: its artwork (or [leading]), its title, all its main artists (or [subtitle]) after the "E"
 * badge, and an optional [trailing] button. [highlighted] marks the playing song. For a song with its ⋮ menu, see
 * [TrackRow]; this one is for lists with their own trailing control (the queue's drag handle).
 */
@Composable
fun SongListItem(
    track: Track,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    subtitle: String = track.artists,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    ListRow(
        title = track.title,
        onClick = onClick,
        leading = leading ?: { Artwork(url = track.imageUrl, size = ListArtworkSize, shape = MaterialTheme.shapes.small) },
        modifier = modifier,
        subtitle = subtitle.ifEmpty { null },
        explicit = track.explicit,
        selected = highlighted,
        trailing = trailing,
    )
}

/** A small heading inside a list ("Now Playing", "Up Next"): Title Small Emphasized on the margin, muted. */
@Composable
fun ListSubheader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(start = screenMargin(), end = screenMargin(), top = 16.dp, bottom = 8.dp),
    )
}
