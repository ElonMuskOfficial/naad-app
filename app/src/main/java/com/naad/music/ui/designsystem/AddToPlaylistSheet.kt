package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.R
import com.naad.music.data.library.Library
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalSnackbars
import com.naad.music.ui.common.songCountText
import kotlinx.coroutines.launch

/**
 * "Add to Playlist" (JioSaavn's name) for one song: a Material modal bottom sheet listing New Playlist and then the
 * user's playlists (most recently changed first). Choosing a playlist adds the song and closes the sheet; New Playlist
 * asks for a name, creates the playlist and adds the song to it. The message says what happened: JioSaavn's
 * "Added To <playlist>", or that the song was already there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(track: Track, library: Library, onDismiss: () -> Unit) {
    val playlists by library.playlists.collectAsStateWithLifecycle(initialValue = emptyList())
    val snackbars = LocalSnackbars.current
    val sheetState = rememberFullSheetState()
    val scope = rememberCoroutineScope()
    var naming by rememberSaveable { mutableStateOf(false) }
    // A playlist has been chosen: further taps, while the sheet closes, do nothing.
    var chosen by remember { mutableStateOf(false) }

    suspend fun addTo(playlistId: Long, name: String) {
        val added = library.addToPlaylist(playlistId, listOf(track))
        snackbars?.show(addedMessage(name, added))
    }

    if (naming) {
        PlaylistNameDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            onDismiss = onDismiss,
            onSubmit = { name ->
                library.createPlaylist(name).onSuccess { id -> addTo(id, name.trim()) }
            },
        )
        return
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Text(
            "Add to Playlist",
            style = MaterialTheme.typography.titleMediumEmphasized,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = screenMargin(), vertical = 12.dp),
        )
        LazyColumn(Modifier.padding(bottom = 16.dp)) {
            item(key = "new") {
                ListRow(
                    title = "New Playlist",
                    onClick = { sheetState.hideThen(scope) { naming = true } },
                    leading = {
                        IconTile(
                            R.drawable.ic_add,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    },
                )
            }
            items(playlists, key = { it.id }) { playlist ->
                ListRow(
                    title = playlist.name,
                    subtitle = songCountText(playlist.songCount),
                    onClick = onClick@{
                        if (chosen) return@onClick
                        chosen = true
                        scope.launch {
                            addTo(playlist.id, playlist.name)
                            sheetState.hide()
                        }.invokeOnCompletion { onDismiss() }
                    },
                    leading = { PlaylistMosaic(playlist.covers) },
                )
            }
        }
    }
}

/** JioSaavn's "Added To <playlist>"; when nothing was added the song was there already. */
internal fun addedMessage(playlistName: String, added: Int): String =
    if (added > 0) "Added To $playlistName" else "This song is already in your playlist."
