package com.naad.music.ui.feature.playlist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.naad.music.model.PlaylistDetails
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
import com.naad.music.ui.designsystem.followersText
import com.naad.music.ui.designsystem.heroLine
import com.naad.music.ui.designsystem.rememberHeaderScrolledAway
import com.naad.music.ui.designsystem.shareLink
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * A playlist (Figma "Playlist · Phone"): the top bar; the cover, title, "JioSaavn · 266.9K Followers",
 * "Playlist · 50 songs · 4 hr 10 min" and the description (two lines at most); Save to Library, Play and Shuffle; every
 * song with its cover, the playing one highlighted; then JioSaavn's rows in its order (Related Playlist, Currently
 * Trending Playlists, Artists).
 */
@Composable
fun PlaylistScreen(playlistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<PlaylistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.playlist(playlistId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val savedIds by container.library.savedIds.collectAsStateWithLifecycle()
    val player = container.playerConnection
    val actions = rememberTrackActions(container)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val loaded = (state as? LoadState.Loaded)?.value
    val saved = loaded != null && loaded.playlist.id in savedIds
    val toggleSave: () -> Unit = {
        if (loaded != null) {
            val playlist = loaded.playlist
            scope.launch {
                container.library.toggleSaved(SavedItem(playlist.id, SavedKind.Playlist, playlist.title, loaded.owner, playlist.imageUrl))
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(
            title = loaded?.playlist?.title.orEmpty(),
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
                            shareLink(context, details.playlist.title, url)
                        }
                    }
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { details ->
                val playlist = details.playlist
                val tracks = details.tracks
                val play = { index: Int, shuffle: Boolean -> player.play(tracks, index, shuffle = shuffle, source = playlist.title) }
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = SectionSpacing)) {
                    item(key = "hero") {
                        CollectionHero(imageUrl = playlist.imageUrl, title = playlist.title) {
                            heroLine(details.owner, details.followerCount?.let(::followersText))?.let { HeroLeadLine(it) }
                            HeroLine(
                                collectionInfoText(
                                    "Playlist",
                                    year = null,
                                    songCount = playlist.songCount ?: tracks.size,
                                    totalSec = tracks.sumOf { it.durationSec },
                                ),
                            )
                            details.description?.let { HeroLine(it, maxLines = 2) }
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
                        TrackRow(track, actions = actions, onClick = { play(index, false) })
                    }
                    sectionRows(details.sections, player, destinations)
                }
            }
        }
    }
}
