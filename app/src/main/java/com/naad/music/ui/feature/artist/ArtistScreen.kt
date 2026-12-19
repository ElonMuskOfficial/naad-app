package com.naad.music.ui.feature.artist

import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.CarouselSection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.model.ArtistDetails
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.sectionRows
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.BackBar
import com.naad.music.ui.designsystem.DetailHeader
import com.naad.music.ui.designsystem.PlayActions
import com.naad.music.ui.designsystem.SectionTitle
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.screenMargin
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
                if (songs.isEmpty() && details.topAlbums.isEmpty() && details.sections.isEmpty()) {
                    EmptyMessage("${details.artist.name} has nothing to show yet.")
                    return@ResourceContent
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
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
                        // The buttons and the track rows each keep 8 dp of their own; the title sits between them.
                        item { SectionTitle("Top songs", Modifier.padding(top = SectionGap - 8.dp)) }
                        itemsIndexed(songs) { index, track ->
                            TrackRow(track, actions = actions, onClick = { player.play(songs, index) })
                        }
                        // The page shows the top few; the full list, page by page, is its own screen.
                        if ((details.songCount ?: 0) > songs.size) {
                            item {
                                TextButton(
                                    onClick = { destinations.openArtistSongs(details.artist.id, details.artist.name) },
                                    modifier = Modifier.padding(horizontal = screenMargin() - 12.dp),
                                ) { Text("See all ${details.songCount} songs") }
                            }
                        }
                    }
                    if (details.topAlbums.isNotEmpty()) {
                        item {
                            CarouselSection(
                                "Albums",
                                details.topAlbums,
                                onClick = { destinations.open(it) },
                                Modifier.padding(top = SectionGap - 8.dp),
                            )
                        }
                    }
                    sectionRows(details.sections, player, destinations)
                }
            }
        }
    }
}
