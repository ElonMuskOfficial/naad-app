package com.naad.music.ui.designsystem

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.TrackActions
import kotlinx.coroutines.launch

/** Which sheet a song row's ⋮ is showing: its menu, or one the menu opens in its place. */
private enum class SongSheet { Menu, AddToPlaylist, Artists }

/**
 * A song row's ⋮: the same sheet as Now Playing's (Figma "Now Playing · More options") with the actions that make sense
 * from a list: the song header, then Like, Play Next, Add to Queue, Add to Playlist (and Remove from Playlist in the
 * user's own playlists), Song Radio, Album and Artists, with JioSaavn's names. In the queue ([onRemoveFromQueue]) Play
 * Next moves the song up ([onPlayNextInQueue], absent for the song already next) and Remove from Queue replaces Add to
 * Queue, since the song is already queued. Choosing an action
 * slides the sheet away first; Like keeps it open; Add to Playlist and (for a song with several artists) Artists open
 * their sheet in its place.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackOptionsSheet(
    track: Track,
    actions: TrackActions,
    onDismiss: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onRemoveFromQueue: (() -> Unit)? = null,
    onPlayNextInQueue: (() -> Unit)? = null,
) {
    var page by rememberSaveable { mutableStateOf(SongSheet.Menu) }
    val library = actions.library
    when (page) {
        SongSheet.Menu -> Unit
        SongSheet.AddToPlaylist -> if (library != null) return AddToPlaylistSheet(track, library, onDismiss)
        SongSheet.Artists -> return ArtistsSheet(track, onDismiss)
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val navigation = LocalTrackNavigation.current
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    fun open(next: SongSheet) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { page = next }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, scrimColor = sheetScrim) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SongHeader(track)
            HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            val liked = actions.isLiked(track)
            OptionRow(
                // JioSaavn's "Like"; it has no word for undoing it.
                if (liked) "Remove from Liked Songs" else "Like",
                if (liked) R.drawable.ic_favorite_filled else R.drawable.ic_favorite,
            ) { actions.toggleLike(track) }
            if (onRemoveFromQueue != null) {
                if (onPlayNextInQueue != null) {
                    OptionRow("Play Next", R.drawable.ic_playlist_play) { close(onPlayNextInQueue) }
                }
                OptionRow("Remove from Queue", R.drawable.ic_delete) { close(onRemoveFromQueue) }
            } else {
                OptionRow("Play Next", R.drawable.ic_playlist_play) { close { actions.playNext(track) } }
                OptionRow("Add to Queue", R.drawable.ic_queue_music) { close { actions.addToQueue(track) } }
            }
            if (library != null) {
                OptionRow("Add to Playlist", R.drawable.ic_playlist_add) { open(SongSheet.AddToPlaylist) }
            }
            if (onRemoveFromPlaylist != null) {
                OptionRow("Remove from Playlist", R.drawable.ic_playlist_remove) { close(onRemoveFromPlaylist) }
            }
            OptionRow("Song Radio", R.drawable.ic_radio) { close { actions.startRadio(track) } }
            val albumId = track.albumId
            if (navigation != null && albumId != null) {
                OptionRow("Album", R.drawable.ic_album, subtitle = track.album) { close { navigation.openAlbum(albumId) } }
            }
            val artists = track.artistRefs
            if (navigation != null && artists.isNotEmpty()) {
                OptionRow("Artists", R.drawable.ic_person, subtitle = artistsSummary(artists.map { it.name })) {
                    if (artists.size == 1) close { navigation.openArtist(artists.single().id) } else open(SongSheet.Artists)
                }
            }
        }
    }
}
