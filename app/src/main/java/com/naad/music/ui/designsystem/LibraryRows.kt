package com.naad.music.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions

/*
 * The list rows of My Library and its song pages (Liked Songs, Recently Played, the user's playlists), from the approved
 * design: 56 dp artwork with small corners, 16 dp gaps, at least 72 dp tall, the title in Body Large Emphasized and the
 * subtitle in Body Medium. The selected (playing) row sits on Secondary Container, inset 4 dp from both edges, with its
 * padding reduced by the same 4 dp so its content stays on the keylines of the other rows.
 */

/** Artwork size in list rows. */
val ListArtworkSize = 56.dp

/** How far a selected row's background is inset from the screen edges. */
private val SelectedInset = 4.dp

/**
 * A list row: [leading] artwork, the title and an optional subtitle, and an optional [trailing] icon button whose 48 dp
 * target ends 4 dp from the screen edge.
 */
@Composable
fun ListRow(
    title: String,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val margin = screenMargin()
    val inset = if (selected) SelectedInset else 0.dp
    val titleColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val subtitleColor = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier
                        .padding(horizontal = inset)
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            // A trailing button's 48 dp target ends 12 dp inside the margin (4 dp from a phone's edge), so its icon lines
            // up with the top bar's.
            .padding(start = margin - inset, end = (if (trailing != null) margin - 12.dp else margin) - inset, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLargeEmphasized,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        trailing?.invoke()
    }
}

/** A tile with one icon on a coloured container: the built-in rows (Liked Songs, Recently Played, New Playlist). */
@Composable
fun IconTile(
    @DrawableRes icon: Int,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = ListArtworkSize,
    iconSize: Dp = 24.dp,
    shape: Shape = MaterialTheme.shapes.small,
) {
    Box(modifier.size(size).clip(shape).background(containerColor), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

/**
 * A user playlist's cover: its first four songs' artwork as a 2x2 mosaic; the first cover alone when it has fewer
 * than four songs; a playlist icon on Surface Container Highest when it is empty.
 */
@Composable
fun PlaylistMosaic(covers: List<String>, modifier: Modifier = Modifier, size: Dp = ListArtworkSize, shape: Shape = MaterialTheme.shapes.small) {
    when {
        covers.size >= 4 -> Column(modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)) {
            covers.take(4).chunked(2).forEach { pair ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    pair.forEach { url ->
                        Artwork(url, Modifier.weight(1f).fillMaxSize(), size = Dp.Unspecified, shape = RectangleShape)
                    }
                }
            }
        }
        covers.isNotEmpty() -> Artwork(covers.first(), modifier, size = size, shape = shape)
        else -> IconTile(
            R.drawable.ic_queue_music,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
            size = size,
            iconSize = size * 0.4f,
            shape = shape,
        )
    }
}

/**
 * A song in a list: its artwork, title and all its main artists, and ⋮ for its options sheet. The song in the player
 * is the selected row. [onRemove] adds "Remove from Playlist" to the sheet (the user's own playlists).
 */
@Composable
fun SongListRow(
    track: Track,
    onClick: () -> Unit,
    actions: TrackActions,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    val nowPlaying = LocalNowPlaying.current
    val isCurrent = nowPlaying.id == track.id
    var menuOpen by remember { mutableStateOf(false) }
    ListRow(
        title = track.title,
        subtitle = track.artists.ifEmpty { null },
        onClick = onClick,
        selected = isCurrent,
        modifier = modifier.then(
            if (isCurrent) Modifier.semantics { stateDescription = if (nowPlaying.isPlaying) "Now playing" else "Paused" } else Modifier,
        ),
        leading = { Artwork(track.imageUrl, size = ListArtworkSize, shape = MaterialTheme.shapes.small) },
        trailing = {
            IconButton(onClick = { menuOpen = true }) {
                Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options for ${track.title}")
            }
        },
    )
    if (menuOpen) TrackOptionsSheet(track, actions, onDismiss = { menuOpen = false }, onRemoveFromPlaylist = onRemove)
}
