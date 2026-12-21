package com.naad.music.ui.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.ui.designsystem.MiniPlayer

/** The pages Now Playing opens: Lyrics, Queue and Recommended (JioSaavn's names). */
enum class PlayerPage(val title: String) { Lyrics("Lyrics"), Queue("Queue"), Recommended("Recommended") }

/**
 * The frame of a Now Playing page (Figma "Now Playing · Lyrics / Queue / Recommended"): a centred title with the
 * collapse arrow on the left, the page, and the mini player at the bottom, which (like the arrow and Back) returns to
 * Now Playing.
 */
@Composable
fun PlayerSubPage(page: PlayerPage, container: AppContainer, onBack: () -> Unit, content: @Composable () -> Unit) {
    val state by container.playerConnection.state.collectAsStateWithLifecycle()
    val player by container.playerConnection.player.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_keyboard_arrow_down), contentDescription = "Back to Now Playing") }
            Text(
                page.title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            // Balances the arrow, so the title is centred on the screen.
            Spacer(Modifier.size(48.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        val mediaPlayer = player
        if (mediaPlayer != null && state.track != null) {
            MiniPlayer(
                player = mediaPlayer,
                state = state,
                onOpen = onBack,
                onSkipTo = container.playerConnection::skipTo,
                stripColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.navigationBarsPadding().padding(bottom = 8.dp),
            )
        }
    }
}
