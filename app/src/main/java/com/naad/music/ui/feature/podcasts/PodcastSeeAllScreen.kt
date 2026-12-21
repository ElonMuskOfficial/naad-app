package com.naad.music.ui.feature.podcasts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.model.PodcastShow
import com.naad.music.model.Section
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.designsystem.BackBar
import com.naad.music.ui.designsystem.MediaTile
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A Podcasts row's full list, a page at a time from `podcastMore`. There is no total, so the list ends when a page adds
 * no new show (`podcastMore` answers an empty page past the end).
 */
class PodcastSeeAllViewModel(private val client: JioSaavnClient, private val row: Section) : ViewModel() {
    var shows by mutableStateOf<LoadState<List<PodcastShow>>>(LoadState.Loading)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set

    private var nextPage = 2
    private var job: Job? = null

    init {
        load()
    }

    fun retry() = load()

    private fun load() {
        job?.cancel()
        shows = LoadState.Loading
        hasMore = false
        loadingMore = false
        loadMoreFailed = false
        nextPage = 2
        job = viewModelScope.launch {
            when (val result = client.podcastMore(row, page = 1)) {
                is SourceResult.Success -> {
                    shows = LoadState.Loaded(appendPage(emptyList(), result.value, Int.MAX_VALUE) { it.id }.items)
                    hasMore = result.value.isNotEmpty()
                }
                is SourceResult.Failure -> shows = LoadState.Failed(result.error)
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (shows as? LoadState.Loaded)?.value ?: return
        val page = nextPage
        loadingMore = true
        loadMoreFailed = false
        job = viewModelScope.launch {
            when (val result = client.podcastMore(row, page)) {
                is SourceResult.Success -> {
                    val appended = appendPage(loaded, result.value, Int.MAX_VALUE) { it.id }
                    shows = LoadState.Loaded(appended.items)
                    hasMore = !appended.complete
                    nextPage = page + 1
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    companion object {
        fun factory(client: JioSaavnClient, row: Section): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = PodcastSeeAllViewModel(client, row) as V
        }
    }
}

/** The shows of a Podcasts row in a grid of cards, like the row's own cards; a show opens its page. */
@Composable
fun PodcastSeeAllScreen(row: Section, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<PodcastSeeAllViewModel>(
        key = "podcastSeeAll-${row.key}",
        factory = PodcastSeeAllViewModel.factory(container.jioSaavn, row),
    )
    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.shows, onRetry = vm::retry) { shows ->
                if (shows.isEmpty()) {
                    EmptyMessage("Nothing here right now.")
                    return@LoadStateContent
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = screenMargin(), end = screenMargin(), bottom = PageBottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            row.title,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    items(shows, key = { it.id }) { show ->
                        // MediaTile takes its width; a grid cell's width depends on the window.
                        BoxWithConstraints {
                            MediaTile(show, maxWidth, MaterialTheme.shapes.extraLarge, onClick = { destinations.open(show) })
                        }
                    }
                    if (vm.hasMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            // Reaching the end of the grid composes this row, which asks for the next page.
                            if (!vm.loadMoreFailed) LaunchedEffect(shows.size) { vm.loadMore() }
                            LoadingMoreRow(vm.loadMoreFailed, vm::loadMore)
                        }
                    }
                }
            }
        }
    }
}
