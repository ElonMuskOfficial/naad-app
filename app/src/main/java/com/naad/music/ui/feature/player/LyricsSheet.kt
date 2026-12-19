package com.naad.music.ui.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.data.jiosaavn.currentLyricIndex
import com.naad.music.model.Lyrics
import com.naad.music.model.Track
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.toLoadState
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.designsystem.sheetScrim
import kotlinx.coroutines.delay

/** How often the highlighted line checks the playback position. */
private const val POSITION_POLL_MS = 200L

/**
 * The playing song's lyrics in a sheet over the player. Synced lyrics follow the song: the current line is highlighted
 * and kept in view, and tapping a line jumps there. Plain lyrics just scroll. Loaded when the sheet opens, and again
 * when the song changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsSheet(track: Track, client: JioSaavnClient, player: Player?, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding().padding(top = 8.dp),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        scrimColor = sheetScrim,
    ) {
        var attempt by remember { mutableIntStateOf(0) }
        val lyrics by produceState<LoadState<Lyrics?>>(LoadState.Loading, track.id, attempt) {
            value = LoadState.Loading
            value = client.lyrics(track.id).toLoadState()
        }
        Box(Modifier.fillMaxSize()) {
            LoadStateContent(lyrics, onRetry = { attempt++ }) { loaded ->
                if (loaded == null) {
                    EmptyMessage("No lyrics for “${track.title}”.")
                } else {
                    LyricsList(track, loaded, player)
                }
            }
        }
    }
}

@Composable
private fun LyricsList(track: Track, lyrics: Lyrics, player: Player?) {
    val position by produceState(player?.currentPosition ?: 0L, player, lyrics.synced) {
        if (!lyrics.synced || player == null) return@produceState
        while (true) {
            value = player.currentPosition
            delay(POSITION_POLL_MS)
        }
    }
    val current = if (lyrics.synced) currentLyricIndex(lyrics.lines, position) else -1
    val listState = rememberLazyListState()
    // Keeps the current line a third of the way down, unless the user is scrolling the lyrics themselves.
    LaunchedEffect(current) {
        if (current < 0 || listState.isScrollInProgress) return@LaunchedEffect
        val third = listState.layoutInfo.viewportSize.height / 3
        listState.animateScrollToItem(current + HEADER_ROWS, scrollOffset = -third)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = screenMargin(), vertical = 8.dp),
    ) {
        item {
            Text(
                track.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artists,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp),
            )
        }
        itemsIndexed(lyrics.lines) { index, line ->
            val start = line.startMs
            val isCurrent = index == current
            Text(
                line.text,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent || !lyrics.synced) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (start != null && player != null) {
                            Modifier.clickable {
                                player.seekTo(start)
                                player.play()
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(vertical = 6.dp),
            )
        }
        lyrics.copyright?.let {
            item {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
                )
            }
        }
    }
}

/** Rows above the first line of lyrics (the title and artist). */
private const val HEADER_ROWS = 1
