package com.naad.music.ui.feature.seeall

import androidx.compose.foundation.layout.Arrangement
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
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.appendPage
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.designsystem.BackBar
import com.naad.music.ui.designsystem.EntityCard
import com.naad.music.ui.designsystem.PageBottomPadding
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

/** The cards of a row's full list in a grid; a song plays with the other songs loaded, a station starts. */
@Composable
fun SeeAllScreen(title: String, link: MoreLink, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<SeeAllViewModel>(key = "seeAll-${link.call}", factory = SeeAllViewModel.factory(container.jioSaavn, link))

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.items, onRetry = vm::retry) { entities ->
                if (entities.isEmpty()) {
                    EmptyMessage("Nothing here right now.")
                    return@LoadStateContent
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 128.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = screenMargin(), end = screenMargin(), bottom = PageBottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    items(entities, key = { it.id }) { entity ->
                        EntityCard(entity, onClick = { openFromRow(entity, entities, container.playerConnection, destinations) })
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
