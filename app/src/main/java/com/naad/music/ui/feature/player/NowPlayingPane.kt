package com.naad.music.ui.feature.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.model.Track
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.ui.common.rememberTrackActions

/** The side pane's width (Figma "Home · Tablet"). */
val NowPlayingPaneWidth = 380.dp

/**
 * Now Playing as a permanent pane beside the content on expanded windows (Figma "Home · Tablet", "Album · Tablet"), in
 * place of the mini player: a Surface Container Low card with extra-large corners holding the same player as the full
 * screen. Open-in-full opens the full player; Lyrics, Queue and Recommended open it on that tab.
 */
@Composable
fun NowPlayingPane(container: AppContainer, onOpenFull: (PlayerPage?) -> Unit, modifier: Modifier = Modifier) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val player by container.playerConnection.player.collectAsStateWithLifecycle()
    val likedIds by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    // The song ⋮ was opened for: the menu stays about it when the next song starts.
    var optionsFor by remember { mutableStateOf<Track?>(null) }
    val track = state.track ?: return

    Surface(
        modifier = modifier.width(NowPlayingPaneWidth).fillMaxHeight(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PlayerTopBar(
                source = state.source,
                onCollapse = { onOpenFull(null) },
                onMore = { optionsFor = track },
                leadingIcon = R.drawable.ic_open_in_full,
                leadingDescription = "Open Now Playing",
                belowStatusBar = false,
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlayerBody(track, liked = track.id in likedIds, onLike = { actions.toggleLike(track) }, player = player)
            }
            BottomActions(track = track, onOpen = onOpenFull)
        }
    }

    optionsFor?.let { NowPlayingOptionsSheet(it, container, actions, onDismiss = { optionsFor = null }) }
}
