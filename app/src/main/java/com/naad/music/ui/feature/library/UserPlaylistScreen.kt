package com.naad.music.ui.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.library.UserPlaylist
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.PlaylistMosaic
import com.naad.music.ui.designsystem.PlaylistNameDialog
import com.naad.music.ui.designsystem.TrackRow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.random.Random

/** What the page is showing: still reading, the playlist, or gone (deleted). */
private sealed interface PlaylistState {
    data object Loading : PlaylistState
    data object Gone : PlaylistState
    data class Found(val playlist: UserPlaylist) : PlaylistState
}

/**
 * One of the user's own playlists (no frame of its own; it follows Liked Songs): the 2x2 cover mosaic, the name,
 * "Playlist · N songs · M min", Play and Shuffle, then the songs in the order they were added. Each song's ⋮ sheet
 * has "Remove from Playlist"; the top bar's ⋮ has Rename Playlist and Delete Playlist (JioSaavn's names). The playlist's
 * name is what Now Playing shows as "Playing from".
 */
@Composable
fun UserPlaylistScreen(playlistId: Long, container: AppContainer, destinations: Destinations) {
    val library = container.library
    val state by remember(playlistId) {
        library.playlists.map { all -> all.firstOrNull { it.id == playlistId }?.let { PlaylistState.Found(it) } ?: PlaylistState.Gone }
    }.collectAsStateWithLifecycle<PlaylistState>(initialValue = PlaylistState.Loading)
    val tracks by remember(playlistId) { library.playlistSongs(playlistId) }.collectAsStateWithLifecycle<List<Track>?>(initialValue = null)
    val actions = rememberTrackActions(container)
    val player = container.playerConnection
    val scope = rememberCoroutineScope()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    val current = state
    val list = tracks
    if (current is PlaylistState.Gone) {
        // Deleted (here or elsewhere): nothing to show, so leave the page.
        LaunchedEffect(Unit) { destinations.back() }
        return
    }
    if (current !is PlaylistState.Found || list == null) {
        Box(Modifier.fillMaxSize()) // the database answers within milliseconds
        return
    }
    val playlist = current.playlist
    SongListPage(
        title = playlist.name,
        subtitle = pageSubtitle("Playlist", list),
        tracks = list,
        onBack = destinations.back,
        onPlay = { player.play(list, shuffle = false, source = playlist.name) },
        onShuffle = { player.play(list, Random.nextInt(list.size), shuffle = true, source = playlist.name) },
        hero = { PlaylistMosaic(playlist.covers, size = HeroSize, shape = MaterialTheme.shapes.extraLarge) },
        empty = "Add songs from their \u22ee menu with Add to Playlist.",
        actions = { PlaylistMenu(onRename = { renaming = true }, onDelete = { deleting = true }) },
    ) {
        itemsIndexed(list, key = { _, track -> track.id }) { index, track ->
            TrackRow(
                track,
                onClick = { player.play(list, index, source = playlist.name) },
                actions = actions,
                onRemove = { scope.launch { library.removeFromPlaylist(playlistId, track.id) } },
            )
        }
    }

    if (renaming) {
        PlaylistNameDialog(
            title = "Rename Playlist",
            confirmLabel = "Rename",
            initialName = playlist.name,
            onDismiss = { renaming = false },
            onSubmit = { name -> library.renamePlaylist(playlistId, name) },
        )
    }
    if (deleting) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete Playlist") },
            // JioSaavn's question.
            text = { Text("Do you want to delete “${playlist.name}”?") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    scope.launch { library.deletePlaylist(playlistId) }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Cancel") } },
        )
    }
}

/** The top bar's ⋮: Rename Playlist and Delete Playlist. */
@Composable
private fun PlaylistMenu(onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Rename Playlist") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_edit), contentDescription = null) },
                onClick = {
                    open = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text("Delete Playlist") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                onClick = {
                    open = false
                    onDelete()
                },
            )
        }
    }
}
