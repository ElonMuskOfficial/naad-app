package com.sahaj.naad.ui.designsystem

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBarDefaults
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
 * here. It sits directly on the navigation bar as a full-width strip with the progress bar edge to edge, in the
 * navigation bar's colour. Its card takes the theme's medium shape and its surfaceContainerHighest colour, so a
 * square shape and the navigation bar's colour are set for this component only (the way Material themes a
 * subtree), and the margins are left out. This wrapper also keeps the `@UnstableApi` opt-in in one place. Tap it
 * to open the full player.
 */
@OptIn(UnstableApi::class)
@Composable
fun MiniPlayer(
    player: Player,
    bitmapLoader: BitmapLoader,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MaterialTheme(
        // The card's colour is the theme's surfaceContainerHighest role; point it at the navigation bar's own
        // container colour so the strip and the bar under it are one colour.
        colorScheme = MaterialTheme.colorScheme.copy(surfaceContainerHighest = ShortNavigationBarDefaults.containerColor),
        shapes = MaterialTheme.shapes.copy(medium = RoundedCornerShape(0.dp)),
    ) {
        MiniController(
            player = player,
            modifier = modifier.fillMaxWidth(),
            bitmapLoader = bitmapLoader,
            onClick = onClick,
        )
    }
}
