package com.naad.music.ui.feature.album

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKind
import com.naad.music.model.AlbumDetails
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.common.sectionRows
import com.naad.music.ui.designsystem.CollectionAction
import com.naad.music.ui.designsystem.CollectionActions
import com.naad.music.ui.designsystem.CollectionHero
import com.naad.music.ui.designsystem.CollectionMenuItem
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeroLeadLine
import com.naad.music.ui.designsystem.HeroLine
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.collectionInfoText
import com.naad.music.ui.designsystem.rememberHeaderScrolledAway
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.designsystem.shareLink
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * An album (Figma "Album · Phone"): the top bar; the cover, title, artists and "Album · 2025 · 7 songs · 33 min";
 * Save to Library, Play and Shuffle; the tracklist, numbered, with the playing song highlighted; the copyright line;
 * then JioSaavn's rows for the album in its order (You Might Like, Top Albums from Same Year, Artists, …).
 */
@Composable
fun AlbumScreen(albumId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<AlbumDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.album(albumId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val savedIds by container.library.savedIds.collectAsStateWithLifecycle()
    val player = container.playerConnection
    val actions = rememberTrackActions(container)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val loaded = (state as? LoadState.Loaded)?.value
    val saved = loaded != null && loaded.album.id in savedIds
    val toggleSave: () -> Unit = {
        if (loaded != null) {
            val album = loaded.album
            scope.launch {
                container.library.toggleSaved(SavedItem(album.id, SavedKind.Album, album.title, album.artists.ifEmpty { null }, album.imageUrl))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(
            title = loaded?.album?.title.orEmpty(),
            scrolled = rememberHeaderScrolledAway(listState),
            onBack = destinations.back,
            menu = loaded?.let { details ->
                { close ->
                    CollectionMenuItem(if (saved) "Remove from Library" else "Save to Library", R.drawable.ic_library_add) {
                        close()
                        toggleSave()
                    }
                    details.shareUrl?.let { url ->
                        CollectionMenuItem("Share", R.drawable.ic_share) {
                            close()
                            shareLink(context, details.album.title, url)
                        }
                    }
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { details ->
                val album = details.album
                val tracks = details.tracks
                val play = { index: Int, shuffle: Boolean -> player.play(tracks, index, shuffle = shuffle, source = album.title) }
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = SectionSpacing)) {
                    item(key = "hero") {
                        CollectionHero(imageUrl = album.imageUrl, title = album.title) {
                            if (album.artists.isNotEmpty()) HeroLeadLine(album.artists)
                            HeroLine(collectionInfoText("Album", album.year, tracks.size, tracks.sumOf { it.durationSec }))
                        }
                    }
                    item(key = "actions") {
                        CollectionActions(
                            onPlay = { play(0, false) },
                            leading = CollectionAction.Save(saved, toggleSave),
                            trailing = CollectionAction.Tonal(R.drawable.ic_shuffle, "Shuffle", enabled = tracks.isNotEmpty()) {
                                play(Random.nextInt(tracks.size), true)
                            },
                            playEnabled = tracks.isNotEmpty(),
                            modifier = Modifier.padding(top = SectionSpacing, bottom = SectionSpacing),
                        )
                    }
                    itemsIndexed(tracks, key = { index, track -> "track-$index-${track.id}" }) { index, track ->
                        TrackRow(track, number = index + 1, actions = actions, onClick = { play(index, false) })
                    }
                    details.copyright?.let { copyright ->
                        item(key = "copyright") {
                            Text(
                                copyright,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = screenMargin(), end = screenMargin(), top = SectionSpacing),
                            )
                        }
                    }
                    sectionRows(details.sections, player, destinations)
                }
            }
        }
    }
}
