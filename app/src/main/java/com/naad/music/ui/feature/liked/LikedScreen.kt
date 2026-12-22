package com.naad.music.ui.feature.liked

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.IconTile
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.feature.library.HeroIconSize
import com.naad.music.ui.feature.library.HeroSize
import com.naad.music.ui.feature.library.SongListPage
import com.naad.music.ui.feature.library.pageSubtitle
import kotlin.random.Random

/** What Now Playing shows as "Playing from", and the page's title (JioSaavn's name). */
private const val LikedSongs = "Liked Songs"

/**
 * Liked Songs (Figma "Liked Songs · Phone"): the heart tile (240 dp, Primary Container, extra-large corners), the
 * title, "Playlist · N songs · M min", Play and Shuffle, then the songs, newest first. Read from the phone only, so
 * it opens without a network.
 */
@Composable
fun LikedScreen(container: AppContainer, destinations: Destinations) {
    val tracks by container.likedSongs.tracks.collectAsStateWithLifecycle<List<Track>?>(initialValue = null)
    val actions = rememberTrackActions(container)
    val player = container.playerConnection

    val list = tracks
    if (list == null) {
        Box(Modifier.fillMaxSize()) // the database answers within milliseconds
        return
    }
    SongListPage(
        title = LikedSongs,
        subtitle = pageSubtitle("Playlist", list),
        tracks = list,
        onBack = destinations.back,
        onPlay = { player.play(list, shuffle = false, source = LikedSongs) },
        onShuffle = { player.play(list, Random.nextInt(list.size), shuffle = true, source = LikedSongs) },
        hero = {
            IconTile(
                R.drawable.ic_favorite_filled,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                size = HeroSize,
                iconSize = HeroIconSize,
                shape = MaterialTheme.shapes.extraLarge,
            )
        },
        empty = "Songs you like will show up here.\nLike a song from its \u22ee menu or the player.",
    ) {
        itemsIndexed(list, key = { _, track -> track.id }) { index, track ->
            TrackRow(track, onClick = { player.play(list, index, source = LikedSongs) }, actions = actions)
        }
    }
}
