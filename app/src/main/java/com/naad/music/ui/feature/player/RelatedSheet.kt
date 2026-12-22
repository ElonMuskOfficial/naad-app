package com.naad.music.ui.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.common.toLoadState
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SingleRow
import com.naad.music.ui.designsystem.SongListItem
import com.naad.music.ui.designsystem.TrackOptionsSheet

/**
 * The Recommended page (Figma "Now Playing · Recommended"): JioSaavn's rows for the playing song (from its song page),
 * loaded again when the song changes. Songs are list rows with ⋮ (the song's options); a row of albums or artists is a
 * row of cards. Tapping a song plays its row; an album or artist opens its page (shrinking the player).
 */
@Composable
fun RecommendedPage(track: Track, container: AppContainer) {
    var attempt by remember { mutableIntStateOf(0) }
    val sections by produceState<LoadState<List<Section>>>(LoadState.Loading, track.id, attempt) {
        value = LoadState.Loading
        value = container.jioSaavn.songSections(track.id).toLoadState()
    }
    val navigation = LocalTrackNavigation.current
    val actions = rememberTrackActions(container)
    var options by remember { mutableStateOf<Track?>(null) }
    val open: (MediaEntity, Section) -> Unit = { entity, section ->
        when (entity) {
            is Track -> {
                val songs = section.items.filterIsInstance<Track>()
                container.playerConnection.play(songs, songs.indexOf(entity), source = "Recommended")
            }
            is Album -> navigation?.openAlbum?.invoke(entity.id)
            is Artist -> navigation?.openArtist?.invoke(entity.id)
            else -> Unit // playlists and stations don't appear in a song's rows
        }
    }
    Box(Modifier.fillMaxSize()) {
        LoadStateContent(sections, onRetry = { attempt++ }) { loaded ->
            val rows = withoutSong(loaded, track.id)
            if (rows.isEmpty()) {
                EmptyMessage("Nothing recommended for “${track.title}” right now.")
                return@LoadStateContent
            }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
                rows.forEach { section ->
                    val songs = section.items.filterIsInstance<Track>()
                    // One row is just a list of songs: show it without a header (the page title says it all).
                    if (rows.size > 1) item(key = "h-${section.key ?: section.title}") { SectionHeader(section.title) }
                    if (songs.size == section.items.size) {
                        items(songs, key = { "s-${section.key ?: section.title}-${it.id}" }) { song ->
                            SongListItem(
                                song,
                                onClick = { open(song, section) },
                                trailing = {
                                    IconButton(onClick = { options = song }) {
                                        Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                            )
                        }
                    } else {
                        item(key = "r-${section.key ?: section.title}") {
                            SingleRow(section.items, onClick = { open(it, section) }, Modifier.padding(top = HeaderToRow))
                        }
                    }
                }
            }
        }
    }
    options?.let { song -> TrackOptionsSheet(song, actions, onDismiss = { options = null }) }
}

/**
 * [sections] without the song [songId] (JioSaavn lists the playing song among its own recommendations), and with each
 * item once (it can repeat one); empty rows go.
 */
internal fun withoutSong(sections: List<Section>, songId: String): List<Section> =
    sections
        .map { section -> section.copy(items = section.items.filterNot { it is Track && it.id == songId }.distinctBy { it.id }) }
        .filter { it.items.isNotEmpty() }
