package com.naad.music.ui.feature.seeall

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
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
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.MediaTile
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A row's full list ("See all"), a page at a time from the call its `view_more` names. There is no total, so the list
 * ends when a page adds nothing new (most of these calls send everything on the first page).
 */
class SeeAllViewModel(private val client: JioSaavnClient, private val link: MoreLink) : ViewModel() {
    var items by mutableStateOf<LoadState<List<MediaEntity>>>(LoadState.Loading)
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
        items = LoadState.Loading
        hasMore = false
        loadMoreFailed = false
        loadingMore = false
        nextPage = 2
        job = viewModelScope.launch {
            when (val result = client.moreItems(link, page = 1)) {
                is SourceResult.Success -> {
                    items = LoadState.Loaded(appendPage(emptyList(), result.value, Int.MAX_VALUE) { it.id }.items)
                    hasMore = result.value.isNotEmpty()
                }
                is SourceResult.Failure -> items = LoadState.Failed(result.error)
            }
        }
    }

    fun loadMore() {
        if (!hasMore || loadingMore) return
        val loaded = (items as? LoadState.Loaded)?.value ?: return
        val page = nextPage
        loadingMore = true
        loadMoreFailed = false
        job = viewModelScope.launch {
            when (val result = client.moreItems(link, page)) {
                is SourceResult.Success -> {
                    val appended = appendPage(loaded, result.value, Int.MAX_VALUE) { it.id }
                    items = LoadState.Loaded(appended.items)
                    hasMore = !appended.complete
                    nextPage = page + 1
                }
                is SourceResult.Failure -> loadMoreFailed = true
            }
            loadingMore = false
        }
    }

    companion object {
        fun factory(client: JioSaavnClient, link: MoreLink): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = SeeAllViewModel(client, link) as V
        }
    }
}

/**
 * A row's full list, in the content pages' style: the top bar with the row's title, then the row's cards
 * ([MediaTile], round for people) in a grid of 116 dp and wider columns. A song plays with the other songs loaded, from
 * the row's title; a station starts; anything else opens its page.
 */
@Composable
fun SeeAllScreen(title: String, link: MoreLink, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<SeeAllViewModel>(key = "seeAll-${link.call}", factory = SeeAllViewModel.factory(container.jioSaavn, link))
    val gridState = rememberLazyGridState()

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(title = title, scrolled = gridState.canScrollBackward, showTitle = true, onBack = destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.items, onRetry = vm::retry) { entities ->
                if (entities.isEmpty()) {
                    EmptyMessage("Nothing here right now.")
                    return@LoadStateContent
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 116.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = screenMargin(), end = screenMargin(), top = HeaderToRow, bottom = SectionSpacing),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // No keys: JioSaavn can list an item twice.
                    items(entities) { entity ->
                        BoxWithConstraints {
                            MediaTile(
                                entity,
                                width = maxWidth,
                                shape = MaterialTheme.shapes.large,
                                onClick = { openFromRow(entity, entities, container.playerConnection, destinations, source = title) },
                            )
                        }
                    }
                    if (vm.hasMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            // Reaching the end of the grid composes this row, which asks for the next page.
                            if (!vm.loadMoreFailed) LaunchedEffect(entities.size) { vm.loadMore() }
                            LoadingMoreRow(vm.loadMoreFailed, vm::loadMore)
                        }
                    }
                }
            }
        }
    }
}
