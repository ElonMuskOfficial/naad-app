package com.naad.music.ui.feature.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.delay

/** How often the highlighted line checks the playback position. */
private const val POSITION_POLL_MS = 200L

/** Lyrics' side margin: the same 24 dp as Now Playing, for the large text. */
private val LyricsMargin = 24.dp

/**
 * The Lyrics page (Figma "Now Playing · Lyrics (synced)" and "(plain)"), loaded for the playing song and again when it
 * changes. Lines are Headline Small Emphasized:
 * - synced lyrics follow the song: the current line in On Surface, the others in Outline (only the colour changes, so
 *   lines never jump), the current line kept a third of the way down, and tapping a line jumps there;
 * - plain lyrics are all in On Surface, with no highlight (pretending to follow the song would mislead);
 * - JioSaavn's copyright line ("Lyrics powered by JioSaavn") closes the page.
 */
@Composable
fun LyricsPage(track: Track, client: JioSaavnClient, player: Player?) {
    var attempt by remember { mutableIntStateOf(0) }
    val lyrics by produceState<LoadState<Lyrics?>>(LoadState.Loading, track.id, attempt) {
        value = LoadState.Loading
        value = client.lyrics(track.id).toLoadState()
    }
    Box(Modifier.fillMaxSize()) {
        LoadStateContent(lyrics, onRetry = { attempt++ }) { loaded ->
            if (loaded == null) EmptyMessage("No lyrics for “${track.title}”.") else LyricsList(loaded, player)
        }
    }
}

@Composable
private fun LyricsList(lyrics: Lyrics, player: Player?) {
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
        listState.animateScrollToItem(current, scrollOffset = -third)
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(start = LyricsMargin, end = LyricsMargin, top = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        itemsIndexed(lyrics.lines) { index, line ->
            val start = line.startMs
            val dimmed = lyrics.synced && index != current
            Text(
                line.text,
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = if (dimmed) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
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
                    ),
            )
        }
        lyrics.copyright?.let {
            item {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}
