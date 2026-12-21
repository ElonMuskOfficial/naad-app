package com.naad.music.ui.designsystem

import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.naad.music.R
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.model.Track
import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.formatDuration
import com.naad.music.ui.common.formatPlayCount
import com.naad.music.ui.common.formatReleaseDate
import kotlinx.coroutines.launch

/**
 * A song's options: a Material modal bottom sheet headed by the song's title (up to two lines), all its artists and its length ("Artist, Artist • 3:45"), with the like toggle and a
 * close button beside it, then a divider and the actions. Opened from a song row's ⋮ and from the full player's ⋮.
 * Choosing an action closes the sheet first, with its slide-down, and then runs it; the like toggle keeps it open.
 * "Go to album" and "Go to artist" appear when the song has an album id / artist ids ([LocalTrackNavigation]).
 * "Add to Playlist" (when [TrackActions.library] is set) swaps this sheet for [AddToPlaylistSheet]; [onRemoveFromPlaylist]
 * adds "Remove from Playlist", for songs listed in one of the user's playlists.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    actions: TrackActions,
    onDismiss: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    var choosingPlaylist by rememberSaveable { mutableStateOf(false) }
    val library = actions.library
    if (choosingPlaylist && library != null) {
        AddToPlaylistSheet(track, library, onDismiss)
        return
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val transparent = ListItemDefaults.colors(containerColor = Color.Transparent)
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    // No drag handle: the header's close button closes it (dragging down still works).
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim, dragHandle = null) {
        val liked = actions.isLiked(track)
        ListItem(
            content = {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (track.explicit) ExplicitBadge()
                        Text(listOfNotNull(track.artists.ifEmpty { null }, track.lengthText()).joinToString(" • "))
                    }
                    // JioSaavn's details for the song, when it gave them: composer, label, release date, plays.
                    track.detailsText()?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconToggleButton(checked = liked, onCheckedChange = { actions.toggleLike(track) }) {
                        Icon(
                            painterResource(if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite),
                            contentDescription = if (liked) "Remove from liked songs" else "Add to liked songs",
                        )
                    }
                    IconButton(onClick = { close() }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Close")
                    }
                }
            },
            colors = transparent,
        )
        HorizontalDivider()
        ListItem(
            onClick = { close { actions.playNext(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_play), contentDescription = null) },
            colors = transparent,
            content = { Text("Play next") },
        )
        ListItem(
            onClick = { close { actions.addToQueue(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_playlist_add), contentDescription = null) },
            colors = transparent,
            content = { Text("Add to queue") },
        )
        if (library != null) {
            ListItem(
                // This sheet slides away and the playlist sheet takes its place.
                onClick = { scope.launch { sheetState.hide() }.invokeOnCompletion { choosingPlaylist = true } },
                leadingContent = { Icon(painterResource(R.drawable.ic_format_list_bulleted_add), contentDescription = null) },
                colors = transparent,
                content = { Text("Add to Playlist") },
            )
        }
        if (onRemoveFromPlaylist != null) {
            ListItem(
                onClick = { close(onRemoveFromPlaylist) },
                leadingContent = { Icon(painterResource(R.drawable.ic_playlist_remove), contentDescription = null) },
                colors = transparent,
                content = { Text("Remove from Playlist") },
            )
        }
        ListItem(
            onClick = { close { actions.startRadio(track) } },
            leadingContent = { Icon(painterResource(R.drawable.ic_radio), contentDescription = null) },
            colors = transparent,
            content = { Text("Start radio") },
        )
        // As in YouTube Music: "Go to artist" opens the first (main) artist; the full player's artist line has each.
        val navigation = LocalTrackNavigation.current
        val albumId = track.albumId
        if (navigation != null && albumId != null) {
            ListItem(
                onClick = { close { navigation.openAlbum(albumId) } },
                leadingContent = { Icon(painterResource(R.drawable.ic_album), contentDescription = null) },
                colors = transparent,
                content = { Text("Go to album") },
            )
        }
        val artist = track.artistRefs.firstOrNull()
        if (navigation != null && artist != null) {
            ListItem(
                onClick = { close { navigation.openArtist(artist.id) } },
                leadingContent = { Icon(painterResource(R.drawable.ic_person), contentDescription = null) },
                colors = transparent,
                content = { Text("Go to artist") },
            )
        }
    }
}

private fun Track.lengthText(): String? = if (durationSec > 0) formatDuration(durationSec) else null

/** "Music: Pritam · Sony Music · Released 6 Oct 2022 · 215M plays", from whatever of those the song has. */
internal fun Track.detailsText(): String? = listOfNotNull(
    composer?.takeIf { it != artists }?.let { "Music: $it" },
    label,
    releaseDate?.let(::formatReleaseDate),
    playCount?.let(::formatPlayCount),
).joinToString(" · ").ifEmpty { null }
