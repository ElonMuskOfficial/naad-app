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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.data.map
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.Page
import com.naad.music.ui.common.PagedViewModel
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.MediaTile
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin

/**
 * A row's full list, in the content pages' style: the top bar with the row's title, then the row's cards
 * ([MediaTile], round for people) in a grid of 116 dp and wider columns. A song plays with the other songs loaded, from
 * the row's title; a station starts; anything else opens its page. Pages come from the call the row's `view_more`
 * names (most of these send everything on the first page).
 */
@Composable
fun SeeAllScreen(title: String, link: MoreLink, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<PagedViewModel<MediaEntity>>(
        key = "seeAll-${link.call}",
        factory = PagedViewModel.factory { page -> container.jioSaavn.moreItems(link, page).map { Page(it) } },
    )
    val gridState = rememberLazyGridState()

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(title = title, scrolled = gridState.canScrollBackward, showTitle = true, onBack = destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(vm.items, onRetry = vm::reload) { entities ->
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
