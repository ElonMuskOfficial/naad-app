package com.naad.music.ui.feature.playlist

import androidx.compose.foundation.layout.padding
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
import com.naad.music.data.library.SavedKey
import com.naad.music.data.library.SavedKind
import com.naad.music.model.PlaylistDetails
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.followersText
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.common.sectionRows
import com.naad.music.ui.designsystem.CollectionAction
import com.naad.music.ui.designsystem.CollectionActions
import com.naad.music.ui.designsystem.CollectionHero
import com.naad.music.ui.designsystem.CollectionList
import com.naad.music.ui.designsystem.CollectionMenuItem
import com.naad.music.ui.designsystem.CollectionScaffold
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeroLeadLine
import com.naad.music.ui.designsystem.HeroLine
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.collectionInfoText
import com.naad.music.ui.designsystem.heroLine
import com.naad.music.ui.designsystem.shareLink
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * A playlist (Figma "Playlist · Phone"): the top bar; the cover, title, "JioSaavn · 266.9K Followers",
 * "Playlist · 50 songs · 4 hr 10 min" and the description (two lines at most); Save to Library, Play and Shuffle; every
 * song with its cover, the playing one highlighted; then JioSaavn's rows in its order (Related Playlist, Currently
 * Trending Playlists, Artists). At expanded width the header moves to a column beside the list, as on an album.
 */
@Composable
fun PlaylistScreen(playlistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<PlaylistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.playlist(playlistId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val savedKeys by container.library.savedKeys.collectAsStateWithLifecycle()
    val player = container.playerConnection
    val actions = rememberTrackActions(container)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val loaded = (state as? LoadState.Loaded)?.value
    val saved = loaded != null && SavedKey(loaded.playlist.id, SavedKind.Playlist) in savedKeys
    val toggleSave: () -> Unit = {
        if (loaded != null) {
            val playlist = loaded.playlist
            scope.launch {
                container.library.toggleSaved(SavedItem(playlist.id, SavedKind.Playlist, playlist.title, loaded.owner, playlist.imageUrl))
            }
        }
    }

    CollectionScaffold(
        listState = listState,
        topBar = { heroAway ->
            CollectionTopBar(
                title = loaded?.playlist?.title.orEmpty(),
                scrolled = heroAway,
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
        },
    ) {
        ResourceContent(vm) { details ->
            val playlist = details.playlist
            val tracks = details.tracks
            val play = { index: Int, shuffle: Boolean? -> player.play(tracks, index, shuffle = shuffle, source = playlist.title) }
            CollectionList(
                listState = listState,
                hero = {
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
                },
                actions = {
                    CollectionActions(
                        onPlay = { play(0, false) },
                        leading = CollectionAction.Save(saved, toggleSave),
                        trailing = CollectionAction.Tonal(R.drawable.ic_shuffle, "Shuffle", enabled = tracks.isNotEmpty()) {
                            play(Random.nextInt(tracks.size), true)
                        },
                        playEnabled = tracks.isNotEmpty(),
                        modifier = Modifier.padding(top = SectionSpacing, bottom = SectionSpacing),
                    )
                },
            ) {
                itemsIndexed(tracks, key = { index, track -> "track-$index-${track.id}" }) { index, track ->
                    TrackRow(track, actions = actions, onClick = { play(index, null) })
                }
                if (details.incomplete) item(key = "incomplete") { LoadingMoreRow(failed = true, onRetry = vm::reload) }
                sectionRows(details.sections, player, destinations)
            }
        }
    }
}
