package com.thethinkers.naad.ui.feature.playlist

import androidx.compose.foundation.layout.PaddingValues
import com.thethinkers.naad.ui.designsystem.PageBottomPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thethinkers.naad.AppContainer
import com.thethinkers.naad.model.PlaylistDetails
import com.thethinkers.naad.ui.Destinations
import com.thethinkers.naad.ui.common.ResourceContent
import com.thethinkers.naad.ui.common.ResourceViewModel
import com.thethinkers.naad.ui.common.rememberTrackActions
import com.thethinkers.naad.ui.designsystem.BackBar
import com.thethinkers.naad.ui.designsystem.DetailHeader
import com.thethinkers.naad.ui.designsystem.PlayActions
import com.thethinkers.naad.ui.designsystem.TrackRow
import com.thethinkers.naad.ui.designsystem.subtitleText
import kotlin.random.Random

@Composable
fun PlaylistScreen(playlistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<PlaylistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.playlist(playlistId) },
    )
    val player = container.playerConnection
    val actions = rememberTrackActions(container)

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            ResourceContent(vm) { details ->
                val tracks = details.tracks
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
                    item {
                        DetailHeader(
                            imageUrl = details.playlist.imageUrl,
                            title = details.playlist.title,
                            subtitle = details.playlist.subtitleText(),
                            description = details.description,
                        )
                    }
                    item {
                        PlayActions(
                            enabled = tracks.isNotEmpty(),
                            onPlay = { player.play(tracks) },
                            onShuffle = { player.play(tracks, Random.nextInt(tracks.size), shuffle = true) },
                        )
                    }
                    itemsIndexed(tracks) { index, track ->
                        TrackRow(track, actions = actions, onClick = { player.play(tracks, index) })
                    }
                }
            }
        }
    }
}
