package com.naad.music.ui.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.common.songCountText
import com.naad.music.ui.common.totalLengthText
import com.naad.music.ui.designsystem.screenMargin

/** The hero tile's size on the song pages (the approved design). */
val HeroSize = 240.dp

/** The glyph on an icon hero tile: a third of the tile, as in the design. */
val HeroIconSize = 80.dp

/**
 * The layout every song page of My Library shares (Figma "Liked Songs · Phone"; Recently Played and the user's
 * playlists follow it): a top bar with Back and optional [actions], the [hero] tile, the title, the subtitle
 * ("Playlist · 8 songs · 34 min"), Play and a tonal Shuffle, then [songs]. [empty] shows under the buttons when there
 * are no songs (Play and Shuffle are then disabled).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListPage(
    title: String,
    subtitle: String,
    tracks: List<Track>,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    hero: @Composable () -> Unit,
    empty: String,
    actions: @Composable () -> Unit = {},
    songs: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        // The app's scaffold already keeps the screen below the status bar.
        TopAppBar(
            title = {},
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
            },
            actions = { actions() },
            windowInsets = WindowInsets(0),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "header") {
                PageHeader(title, subtitle, hero, enabled = tracks.isNotEmpty(), onPlay = onPlay, onShuffle = onShuffle)
            }
            if (tracks.isEmpty()) {
                item(key = "empty") {
                    Text(
                        empty,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp),
                    )
                }
            } else {
                songs()
            }
        }
    }
}

@Composable
private fun PageHeader(
    title: String,
    subtitle: String,
    hero: @Composable () -> Unit,
    enabled: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(start = screenMargin(), end = screenMargin(), top = 8.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        hero()
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineMediumEmphasized,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        PlayButtons(enabled, onPlay, onShuffle)
    }
}

/** Play (filled, with its label) and Shuffle (tonal, icon only), both 56 dp: the design's medium buttons. */
@Composable
private fun PlayButtons(enabled: Boolean, onPlay: () -> Unit, onShuffle: () -> Unit) {
    val height = ButtonDefaults.MediumContainerHeight
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(
            onClick = onPlay,
            enabled = enabled,
            modifier = Modifier.heightIn(min = height),
            contentPadding = ButtonDefaults.contentPaddingFor(height, hasStartIcon = true),
        ) {
            Icon(painterResource(R.drawable.ic_play_arrow), contentDescription = null, Modifier.size(ButtonDefaults.iconSizeFor(height)))
            Spacer(Modifier.size(ButtonDefaults.iconSpacingFor(height)))
            Text("Play", style = ButtonDefaults.textStyleFor(height), maxLines = 1, softWrap = false)
        }
        FilledTonalIconButton(
            onClick = onShuffle,
            enabled = enabled,
            modifier = Modifier.size(IconButtonDefaults.mediumContainerSize()),
        ) {
            Icon(
                painterResource(R.drawable.ic_shuffle),
                contentDescription = "Shuffle",
                modifier = Modifier.size(IconButtonDefaults.mediumIconSize),
            )
        }
    }
}

/** "Playlist · 8 songs · 34 min": [kind] (if any), the song count and the total length. */
fun pageSubtitle(kind: String?, tracks: List<Track>): String =
    listOfNotNull(kind, songCountText(tracks.size), totalLengthText(tracks.sumOf { it.durationSec }))
        .joinToString(" · ")
