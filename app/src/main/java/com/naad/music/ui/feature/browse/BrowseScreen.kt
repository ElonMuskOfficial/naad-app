package com.naad.music.ui.feature.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.model.Channel
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin

/** The narrowest a Browse tile gets; a phone fits three across (121 dp each on a 412 dp screen). */
val ChannelTileMinWidth = 116.dp

/** Between Browse tiles: 8 dp across, 16 dp down (the design's grid). */
private val TileGapX = 8.dp
private val TileGapY = 16.dp

/**
 * Browse (Figma "Browse · Phone"): JioSaavn's channels (moods, genres, decades) as a grid of tiles under a top bar with
 * the page's title. A tile opens the channel's page.
 *
 * The design's ⋮ is left out: JioSaavn's Browse list has nothing to share or save.
 */
@Composable
fun BrowseScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<List<Channel>>>(
        key = "browse",
        factory = ResourceViewModel.factory { container.jioSaavn.browse() },
    )
    val gridState = rememberLazyGridState()
    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(title = "Browse", scrolled = gridState.canScrollBackward, showTitle = true, onBack = destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { channels ->
                if (channels.isEmpty()) {
                    EmptyMessage("Nothing to show right now.")
                    return@ResourceContent
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = ChannelTileMinWidth),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = screenMargin(), end = screenMargin(), top = HeaderToRow, bottom = SectionSpacing),
                    horizontalArrangement = Arrangement.spacedBy(TileGapX),
                    verticalArrangement = Arrangement.spacedBy(TileGapY),
                ) {
                    items(channels, key = { it.id }) { channel ->
                        BoxWithConstraints {
                            ChannelTile(channel, width = maxWidth, onClick = { destinations.openChannel(channel.id) })
                        }
                    }
                }
            }
        }
    }
}

/** A Browse tile: the channel's square picture with large corners, and its name on one line under it. */
@Composable
fun ChannelTile(channel: Channel, width: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.width(width).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Artwork(url = channel.imageUrl, size = width, shape = MaterialTheme.shapes.large)
        Text(
            channel.title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The first [rows] rows of the Browse grid, for a page that already scrolls (Search). Laid out like [BrowseScreen]'s
 * grid: as many columns of at least [ChannelTileMinWidth] as fit.
 */
@Composable
fun ChannelGridPreview(channels: List<Channel>, rows: Int, onOpen: (Channel) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = screenMargin())) {
        val columns = gridColumns(maxWidth, ChannelTileMinWidth, TileGapX)
        val tileWidth = (maxWidth - TileGapX * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(TileGapY)) {
            channels.take(columns * rows).chunked(columns).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(TileGapX)) {
                    line.forEach { channel -> ChannelTile(channel, tileWidth, onClick = { onOpen(channel) }) }
                    // A short last row keeps its tiles at the grid's width.
                    repeat(columns - line.size) { Spacer(Modifier.width(tileWidth)) }
                }
            }
        }
    }
}

/** How many columns of at least [minWidth], [gap] apart, fit in [width] (at least one), as `GridCells.Adaptive` counts. */
fun gridColumns(width: Dp, minWidth: Dp, gap: Dp): Int =
    ((width + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
