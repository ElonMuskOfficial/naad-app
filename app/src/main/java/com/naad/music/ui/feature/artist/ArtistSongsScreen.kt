package com.naad.music.ui.feature.artist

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
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.map
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadMoreEffect
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.Page
import com.naad.music.ui.common.PagedViewModel
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.common.songCountText
import com.naad.music.ui.designsystem.CollectionAction
import com.naad.music.ui.designsystem.CollectionActions
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import kotlin.random.Random

/**
 * The "See all" page for an artist's songs, in the artist page's style: the top bar with the artist's name, "Top Songs"
 * with the song count, Play and Shuffle, and the song rows, most popular first; more load as the list nears its end.
 * Play and Shuffle use the songs loaded so far.
 */
@Composable
fun ArtistSongsScreen(artistId: String, artistName: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<PagedViewModel<Track>>(
        // artistSongs counts its pages from 0.
        factory = PagedViewModel.factory { page ->
            container.jioSaavn.artistSongs(artistId, page - 1).map { Page(it.tracks, it.total) }
        },
    )
    val player = container.playerConnection
    val actions = rememberTrackActions(container)
    val listState = rememberLazyListState()

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(
            title = artistName,
            scrolled = listState.canScrollBackward,
            showTitle = true,
            onBack = destinations.back,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.items, onRetry = vm::reload) { songs ->
                if (songs.isEmpty()) {
                    EmptyMessage("$artistName has no songs to show yet.")
                    return@LoadStateContent
                }
                if (vm.hasMore && !vm.loadMoreFailed) LoadMoreEffect(listState, vm::loadMore)
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = SectionSpacing)) {
                    item(key = "header") {
                        SectionHeader("Top Songs", subtitle = songCountText(vm.total))
                    }
                    item(key = "actions") {
                        CollectionActions(
                            onPlay = { player.play(songs, shuffle = false, source = artistName) },
                            leading = null,
                            trailing = CollectionAction.Tonal(R.drawable.ic_shuffle, "Shuffle") {
                                player.play(songs, Random.nextInt(songs.size), shuffle = true, source = artistName)
                            },
                            modifier = Modifier.padding(top = SectionSpacing - HeaderToRow, bottom = SectionSpacing),
                        )
                    }
                    itemsIndexed(songs, key = { index, track -> "track-$index-${track.id}" }) { index, track ->
                        TrackRow(track, actions = actions, onClick = { player.play(songs, index, source = artistName) })
                    }
                    if (vm.hasMore) item(key = "more") { LoadingMoreRow(vm.loadMoreFailed, vm::loadMore) }
                }
            }
        }
    }
}
