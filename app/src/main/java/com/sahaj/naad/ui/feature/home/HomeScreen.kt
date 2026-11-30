package com.sahaj.naad.ui.feature.home

import com.sahaj.naad.ui.designsystem.PageTopPadding
import com.sahaj.naad.ui.designsystem.PageBottomPadding
import com.sahaj.naad.ui.designsystem.SectionGap
import com.sahaj.naad.ui.designsystem.CarouselSection
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.Section
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.ResourceContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.designsystem.NaadHeader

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
        // The list sets all the spacing: the same gap between the heading and every section, none added by them.
        LazyColumn(
            contentPadding = PaddingValues(top = PageTopPadding, bottom = PageBottomPadding),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            item { NaadHeader() }
            items(sections) { section ->
                val tracks = section.items.filterIsInstance<Track>()
                CarouselSection(section.title, section.items, onClick = { entity ->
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
