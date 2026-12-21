package com.naad.music.ui.feature.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.Channel
import com.naad.music.model.ChannelPage
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.sectionRows
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.CollectionMenuItem
import com.naad.music.ui.designsystem.CollectionTopBar
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.rememberHeaderScrolledAway
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.designsystem.shareLink

/**
 * A Browse channel (Figma "Mood · Phone"): the top bar (Back, and ⋮ with Share), the channel's picture and name, then
 * JioSaavn's rows for it (`channel.getDetails`: Top Playlists, Radio Stations, Top Songs, …) in its order and layout
 * ([sectionRows]: two-row rows as a two-row grid, the rest single rows; no hero carousel, the picture is the hero).
 * A song plays with the rest of its row, a station starts, anything else opens its page. JioSaavn sends no "See all"
 * for channel rows.
 */
@Composable
fun ChannelScreen(channelId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<ChannelPage>>(
        factory = ResourceViewModel.factory { container.jioSaavn.channel(channelId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val channel = (state as? LoadState.Loaded)?.value?.channel

    Column(Modifier.fillMaxSize()) {
        CollectionTopBar(
            title = channel?.title.orEmpty(),
            scrolled = rememberHeaderScrolledAway(listState),
            onBack = destinations.back,
            menu = channel?.shareUrl?.let { url ->
                { close ->
                    CollectionMenuItem("Share", R.drawable.ic_share) {
                        close()
                        shareLink(context, channel.title, url)
                    }
                }
            },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { page ->
                val sections = page.rows.map { it.section.copy(subtitle = it.subtitle, scrollType = it.scrollType) }
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = SectionSpacing)) {
                    item(key = "hero") { ChannelHero(page.channel) }
                    if (sections.isEmpty()) {
                        item(key = "empty") { EmptyMessage("Nothing to show right now.") }
                    }
                    sectionRows(sections, container.playerConnection, destinations)
                }
            }
        }
    }
}

/** The channel's picture (200 dp, extra-large corners) centred, and its name under it in Headline Large Emphasized. */
@Composable
private fun ChannelHero(channel: Channel) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = screenMargin()).padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Artwork(url = channel.imageUrl, size = 200.dp, shape = MaterialTheme.shapes.extraLarge)
        Text(
            channel.title,
            style = MaterialTheme.typography.headlineLargeEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
