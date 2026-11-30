package com.sahaj.naad.ui.feature.artist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.ArtistDetails
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.ResourceContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.BackBar
import com.sahaj.naad.ui.designsystem.DetailHeader
import com.sahaj.naad.ui.designsystem.EntityCard
import com.sahaj.naad.ui.designsystem.PlayActions
import com.sahaj.naad.ui.designsystem.SectionTitle
import com.sahaj.naad.ui.designsystem.TrackRow
import com.sahaj.naad.ui.designsystem.screenMargin
import kotlin.random.Random

@Composable
fun ArtistScreen(artistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<ArtistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.artist(artistId) },
    )
    val player = container.playerConnection
    val actions = rememberTrackActions(container)

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { details ->
                val songs = details.topSongs
                if (songs.isEmpty() && details.topAlbums.isEmpty()) {
                    EmptyMessage("${details.artist.name} has nothing to show yet.")
                    return@ResourceContent
                }
                LazyColumn(Modifier.fillMaxSize()) {
                    item {
                        DetailHeader(
                            imageUrl = details.artist.imageUrl,
                            title = details.artist.name,
                            subtitle = details.subtitle,
                            circularArtwork = true,
                        )
                    }
                    if (songs.isNotEmpty()) {
                        item {
                            PlayActions(
                                onPlay = { player.play(songs) },
                                onShuffle = { player.play(songs, Random.nextInt(songs.size), shuffle = true) },
                            )
                        }
                        item { SectionTitle("Top songs") }
                        itemsIndexed(songs) { index, track ->
                            TrackRow(track, actions = actions, onClick = { player.play(songs, index) })
                        }
                    }
                    if (details.topAlbums.isNotEmpty()) {
                        item { SectionTitle("Albums", Modifier.padding(top = 8.dp)) }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = screenMargin()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(details.topAlbums) { _, album ->
                                    EntityCard(album, onClick = { destinations.open(album) })
                                }
                            }
                        }
                        item { Box(Modifier.padding(bottom = 16.dp)) }
                    }
                }
            }
        }
    }
}
