package com.sahaj.naad.ui.feature.playlist

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.PlaylistDetails
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.LoadStateContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.BackBar
import com.sahaj.naad.ui.designsystem.DetailHeader
import com.sahaj.naad.ui.designsystem.PlayActions
import com.sahaj.naad.ui.designsystem.TrackRow
import com.sahaj.naad.ui.designsystem.subtitleText
import kotlin.random.Random

@Composable
fun PlaylistScreen(playlistId: String, container: AppContainer, destinations: Destinations) {
    val vm = viewModel<ResourceViewModel<PlaylistDetails>>(
        factory = ResourceViewModel.factory { container.jioSaavn.playlist(playlistId) },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val player = container.playerConnection
    val actions = rememberTrackActions(container)

    Column(Modifier.fillMaxSize()) {
        BackBar(destinations.back)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LoadStateContent(state, onRetry = vm::reload) { details ->
                val tracks = details.tracks
                LazyColumn(Modifier.fillMaxSize()) {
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
