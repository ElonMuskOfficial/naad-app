package com.sahaj.naad.ui.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.Section
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.LoadStateContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.designsystem.EntityCard
import com.sahaj.naad.ui.designsystem.NaadHeader
import com.sahaj.naad.ui.designsystem.SectionTitle

/** JioSaavn's home feed: rows of songs, albums and playlists. A song plays the rest of its row. */
@Composable
fun HomeScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        factory = ResourceViewModel.factory { container.jioSaavn.home() },
    )
    val state by vm.state.collectAsStateWithLifecycle()

    // The logo bar stays put while the feed scrolls under it, and also shows while loading or on error.
    Column(Modifier.fillMaxSize()) {
        NaadHeader()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(state, onRetry = vm::reload) { sections ->
                if (sections.isEmpty()) {
                    EmptyMessage("Nothing to show right now.")
                    return@LoadStateContent
                }
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(sections.size) { index ->
                        val section = sections[index]
                        val tracks = section.items.filterIsInstance<Track>()
                        Column {
                            SectionTitle(section.title)
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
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
    }
}
