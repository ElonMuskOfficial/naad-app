package com.naad.music.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.observeState
import com.naad.music.R
import kotlinx.coroutines.delay

/**
 * The icon inside a play / pause button: Play, Pause, or Material's loading indicator while the song loads (Figma
 * "Now Playing · State Buffering"). The button keeps working while it loads: a tap pauses.
 */
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayPauseIcon(player: Player?, showPlay: Boolean, iconSize: Dp, loadingSize: Dp) {
    val label = if (showPlay) "Play" else "Pause"
    if (rememberIsLoading(player)) {
        LoadingIndicator(Modifier.size(loadingSize).semantics { contentDescription = label }, color = LocalContentColor.current)
    } else {
        Icon(
            painterResource(if (showPlay) R.drawable.ic_play_arrow else R.drawable.ic_pause),
            contentDescription = label,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** True once [player] has been buffering, with play requested, for [LOADING_DELAY_MS]: short waits don't flash. */
@OptIn(UnstableApi::class)
@Composable
private fun rememberIsLoading(player: Player?): Boolean {
    var buffering by remember(player) { mutableStateOf(false) }
    LaunchedEffect(player) {
        player?.observeState(Player.EVENT_PLAYBACK_STATE_CHANGED, Player.EVENT_PLAY_WHEN_READY_CHANGED) {
            buffering = it.playWhenReady && it.playbackState == Player.STATE_BUFFERING
        }?.observe()
    }
    val loading by produceState(false, buffering) {
        value = false
        if (buffering) {
            delay(LOADING_DELAY_MS)
            value = true
        }
    }
    return loading
}

private const val LOADING_DELAY_MS = 300L
