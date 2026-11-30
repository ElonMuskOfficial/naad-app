package com.sahaj.naad.ui.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.Section
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.ResourceContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.designsystem.EntityCard
import com.sahaj.naad.ui.designsystem.NaadHeader
import com.sahaj.naad.ui.designsystem.SectionTitle
import com.sahaj.naad.ui.designsystem.screenMargin

/** JioSaavn's home feed: rows of songs, albums and playlists. A song plays the rest of its row. */
@Composable
fun HomeScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        factory = ResourceViewModel.factory { container.jioSaavn.home() },
    )

    // The Naad heading is the first item of the feed, so it scrolls away with it. While loading or on an error
    // there is no feed, and so no heading.
    ResourceContent(vm) { sections ->
        if (sections.isEmpty()) {
            EmptyMessage("Nothing to show right now.")
            return@ResourceContent
        }
        // Sections are 16 dp apart; the heading sits right above the first one, with only the section title's own
        // top padding between them.
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
            item { NaadHeader() }
            items(sections.size) { index ->
                val section = sections[index]
                val tracks = section.items.filterIsInstance<Track>()
                Column(Modifier.padding(top = if (index == 0) 0.dp else 16.dp)) {
                    SectionTitle(section.title)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = screenMargin()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(section.items) { _, entity ->
                            EntityCard(entity, onClick = {
                                if (entity is Track) {
                                    container.playerConnection.play(tracks, tracks.indexOf(entity))
                                } else {
                                    destinations.open(entity)
                                }
                            })
                        }
                    }
                }
            }
        }
    }
}
