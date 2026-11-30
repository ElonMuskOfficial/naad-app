package com.sahaj.naad.ui.feature.liked

import androidx.compose.foundation.layout.PaddingValues
import com.sahaj.naad.ui.designsystem.PageTopPadding
import com.sahaj.naad.ui.designsystem.PageBottomPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.PlayActions
import com.sahaj.naad.ui.designsystem.SectionTitle
import com.sahaj.naad.ui.designsystem.TrackRow
import kotlin.random.Random

/** Liked songs, newest first. Read from the local DataStore only, so it opens without a network. */
@Composable
fun LikedScreen(container: AppContainer) {
    val tracks by container.likedSongs.tracks.collectAsStateWithLifecycle<List<Track>?>(initialValue = null)
    val actions = rememberTrackActions(container)
    val player = container.playerConnection

    val list = tracks
    when {
        list == null -> Box(Modifier.fillMaxSize()) // the file is read within milliseconds
        list.isEmpty() -> EmptyMessage("Songs you like will show up here.\nLike a song from its \u22ee menu or the player.")
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = PageTopPadding, bottom = PageBottomPadding),
        ) {
            item { SectionTitle("Liked songs") }
            item {
                PlayActions(
                    onPlay = { player.play(list) },
                    onShuffle = { player.play(list, Random.nextInt(list.size), shuffle = true) },
                )
            }
            itemsIndexed(list, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, actions = actions, onClick = { player.play(list, index) })
            }
        }
    }
}
