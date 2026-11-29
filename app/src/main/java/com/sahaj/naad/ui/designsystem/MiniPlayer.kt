package com.sahaj.naad.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.material3.MiniController

/**
 * The mini player is Media3's own [MiniController] (artwork, title, artist, previous / play-pause / next and a
 * progress bar), not our own implementation: it takes the app's Material theme and nothing else is maintained
 * here. This wrapper only floats it above the navigation bar and keeps the `@UnstableApi` opt-in in one place.
 * Tap it to open the full player.
 */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    player: Player,
    bitmapLoader: BitmapLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MiniController(
        player = player,
        modifier = modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        bitmapLoader = bitmapLoader,
        onClick = onClick,
    )
}
