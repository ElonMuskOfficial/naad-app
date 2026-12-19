package com.naad.music.ui.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.naad.music.AppContainer
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.MediaEntity
import com.naad.music.model.Section
import com.naad.music.model.Track
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LocalTrackNavigation
import com.naad.music.ui.common.toLoadState
import com.naad.music.ui.designsystem.CarouselSection
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.designsystem.sheetScrim

/**
 * What JioSaavn relates to the playing song, as its song page shows it: You Might Like, Top Songs By Same Artists,
 * Currently Trending, and so on, with the server's titles and order. A song plays with the rest of its row; an album or
 * artist opens its page (which shrinks the player). Loaded when the sheet opens, and again when the song changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelatedSheet(track: Track, container: AppContainer, onDismiss: () -> Unit) {
    val navigation = LocalTrackNavigation.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding().padding(top = 8.dp),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        scrimColor = sheetScrim,
    ) {
        var attempt by remember { mutableIntStateOf(0) }
        val sections by produceState<LoadState<List<Section>>>(LoadState.Loading, track.id, attempt) {
            value = LoadState.Loading
            value = container.jioSaavn.songSections(track.id).toLoadState()
        }
        Box(Modifier.fillMaxSize()) {
            LoadStateContent(sections, onRetry = { attempt++ }) { rows ->
                if (rows.isEmpty()) {
                    EmptyMessage("Nothing related to “${track.title}” right now.")
                    return@LoadStateContent
                }
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = PageBottomPadding),
                    verticalArrangement = Arrangement.spacedBy(SectionGap),
                ) {
                    item {
                        Text(
                            "Related to “${track.title}”",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(horizontal = screenMargin()),
                        )
                    }
                    items(rows) { section ->
                        CarouselSection(section.title, section.items, onClick = { entity ->
                            open(entity, section.items, container, navigation?.openAlbum, navigation?.openArtist, onDismiss)
                        })
                    }
                }
            }
        }
    }
}

private fun open(
    entity: MediaEntity,
    row: List<MediaEntity>,
    container: AppContainer,
    openAlbum: ((String) -> Unit)?,
    openArtist: ((String) -> Unit)?,
    close: () -> Unit,
) {
    when (entity) {
        is Track -> {
            val tracks = row.filterIsInstance<Track>()
            container.playerConnection.play(tracks, tracks.indexOf(entity))
            close()
        }
        is Album -> openAlbum?.let { close(); it(entity.id) }
        is Artist -> openArtist?.let { close(); it(entity.id) }
        // Playlists and stations don't appear in a song's rows; nothing to do if one ever does.
        else -> Unit
    }
}
