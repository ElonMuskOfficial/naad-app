package com.naad.music.ui.feature.podcasts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.model.BrowseRow
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.openFromRow
import com.naad.music.ui.designsystem.SectionBlock
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.screenMargin

/**
 * The Podcasts tab (Figma "Podcasts · Phone"): the "Podcasts" title, then every row JioSaavn's podcast home
 * (`podcast.getAll`) sends, in its `position` order and laid out like Home ([SectionBlock]): the first row is the hero
 * carousel, the rest single rows, each with JioSaavn's subtitle under its title and "See all" where the row has a full
 * list. A show opens its page.
 *
 * The design's search button is left out: Search has no podcast results to focus on.
 */
@Composable
fun PodcastsScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<List<BrowseRow>>>(
        key = "podcasts",
        factory = ResourceViewModel.factory { container.jioSaavn.podcastHome() },
    )
    // The app scaffold already keeps every screen below the status bar.
    ResourceContent(vm) { rows ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = SectionSpacing),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing),
        ) {
            item(key = "title") { PodcastsTitle() }
            itemsIndexed(rows, key = { index, row -> "row-$index-${row.section.key ?: row.section.title}" }) { index, row ->
                // BrowseRow keeps the subtitle and layout hint beside its section; SectionBlock reads them from the section.
                val section = row.section.copy(subtitle = row.subtitle, scrollType = row.scrollType)
                SectionBlock(
                    section = section,
                    index = index,
                    onClick = { entity ->
                        openFromRow(entity, section.items, container.playerConnection, destinations, source = section.title)
                    },
                    onSeeAll = section.more?.let { { destinations.openPodcastSeeAll(section) } },
                )
            }
        }
    }
}

/** "Podcasts" in Headline Medium Emphasized, 64 dp tall like Home's title; scrolls away with the rows. */
@Composable
private fun PodcastsTitle() {
    Text(
        "Podcasts",
        style = MaterialTheme.typography.headlineMediumEmphasized,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .wrapContentHeight()
            .padding(horizontal = screenMargin()),
    )
}
