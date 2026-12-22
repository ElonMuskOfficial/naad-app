package com.naad.music.ui.feature.library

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
import kotlin.random.Random

/** JioSaavn's name; also what Now Playing shows as "Playing from". */
private const val RecentlyPlayed = "Recently Played"

/**
 * Recently Played (no frame of its own; it follows Liked Songs): the history tile on Tertiary Container, the title,
 * "N songs · M min", Play and Shuffle, then the songs, last played first (the library keeps the latest 200).
 */
@Composable
fun RecentlyPlayedScreen(container: AppContainer, destinations: Destinations) {
    val tracks by container.library.recentlyPlayed.collectAsStateWithLifecycle<List<Track>?>(initialValue = null)
    val actions = rememberTrackActions(container)
    val player = container.playerConnection

    val list = tracks
    if (list == null) {
        Box(Modifier.fillMaxSize()) // the database answers within milliseconds
        return
    }
    SongListPage(
        title = RecentlyPlayed,
        subtitle = pageSubtitle(kind = null, list),
        tracks = list,
        onBack = destinations.back,
        onPlay = { player.play(list, shuffle = false, source = RecentlyPlayed) },
        onShuffle = { player.play(list, Random.nextInt(list.size), shuffle = true, source = RecentlyPlayed) },
        hero = {
            IconTile(
                R.drawable.ic_history,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                size = HeroSize,
                iconSize = HeroIconSize,
                shape = MaterialTheme.shapes.extraLarge,
            )
        },
        empty = "Songs you play will show up here.",
    ) {
        itemsIndexed(list, key = { _, track -> track.id }) { index, track ->
            TrackRow(track, onClick = { player.play(list, index, source = RecentlyPlayed) }, actions = actions)
        }
    }
}
