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
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.data.map
import com.naad.music.model.PodcastShow
import com.naad.music.model.Section
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.Page
import com.naad.music.ui.common.PagedViewModel
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.MediaTile
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.screenMargin

/** The shows of a Podcasts row in a grid of cards, like the row's own cards; a show opens its page. */
@Composable
fun PodcastSeeAllScreen(row: Section, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<PagedViewModel<PodcastShow>>(
        key = "podcastSeeAll-${row.key}",
        factory = PagedViewModel.factory { page -> container.jioSaavn.podcastMore(row, page).map { Page(it) } },
    )
    val gridState = rememberLazyGridState()
    Column(Modifier.fillMaxSize()) {
        // The same top bar as Browse: Back and the row's title.
        CollectionTopBar(title = row.title, scrolled = gridState.canScrollBackward, showTitle = true, onBack = destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.items, onRetry = vm::reload) { shows ->
                if (shows.isEmpty()) {
                    EmptyMessage("Nothing here right now.")
                    return@LoadStateContent
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = screenMargin(), end = screenMargin(), bottom = PageBottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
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
