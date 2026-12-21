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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadMoreEffect
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.CollectionAction
import com.naad.music.ui.designsystem.CollectionActions
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.songCountText
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Every song of an artist, most popular first, 50 at a time (`artist.getArtistPageDetails` with `page`). The next page
 * loads as the list nears its end; it stops at the artist's song count or when a page adds nothing new.
 */
class ArtistSongsViewModel(private val client: JioSaavnClient, private val artistId: String) : ViewModel() {
    var songs by mutableStateOf<LoadState<List<Track>>>(LoadState.Loading)
        private set
    var total by mutableIntStateOf(0)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set

    private var nextPage = 1
    private var job: Job? = null

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        job?.cancel()
        songs = LoadState.Loading
        hasMore = false
        loadMoreFailed = false
        loadingMore = false
        nextPage = 1
        job = viewModelScope.launch {
            when (val result = client.artistSongs(artistId, page = 0)) {
                is SourceResult.Success -> {
                    val first = appendPage(emptyList(), result.value.tracks, result.value.total) { it.id }
                    total = result.value.total
                    songs = LoadState.Loaded(first.items)
                    hasMore = !first.complete
                }
                is SourceResult.Failure -> songs = LoadState.Failed(result.error)
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (songs as? LoadState.Loaded)?.value ?: return
        val page = nextPage
        loadingMore = true
        loadMoreFailed = false
        job = viewModelScope.launch {
            when (val result = client.artistSongs(artistId, page)) {
                is SourceResult.Success -> {
                    val appended = appendPage(loaded, result.value.tracks, total) { it.id }
                    songs = LoadState.Loaded(appended.items)
                    hasMore = !appended.complete
                    nextPage = page + 1
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    companion object {
        fun factory(client: JioSaavnClient, artistId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <V : ViewModel> create(modelClass: Class<V>): V = ArtistSongsViewModel(client, artistId) as V
            }
    }
}

/**
 * The "See all" page for an artist's songs, in the artist page's style: the top bar with the artist's name, "Top Songs"
 * with the song count, Play and Shuffle, and the song rows. Play and Shuffle use the songs loaded so far.
 */
@Composable
fun ArtistSongsScreen(artistId: String, artistName: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ArtistSongsViewModel>(factory = ArtistSongsViewModel.factory(container.jioSaavn, artistId))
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
            LoadStateContent(vm.songs, onRetry = vm::retry) { songs ->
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
                            onPlay = { player.play(songs, source = artistName) },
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
