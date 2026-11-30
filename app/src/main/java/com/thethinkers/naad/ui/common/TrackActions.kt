package com.thethinkers.naad.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thethinkers.naad.AppContainer
import com.thethinkers.naad.model.Track

/** What a song row can do beyond playing: like it, or queue it. */
@Stable
class TrackActions(
    private val likedIds: Set<String>,
    private val onToggleLike: (Track) -> Unit,
    private val onPlayNext: (Track) -> Unit,
    private val onAddToQueue: (Track) -> Unit,
) {
    fun isLiked(track: Track): Boolean = track.id in likedIds
    fun toggleLike(track: Track) = onToggleLike(track)
    fun playNext(track: Track) = onPlayNext(track)
    fun addToQueue(track: Track) = onAddToQueue(track)
}

@Composable
fun rememberTrackActions(container: AppContainer): TrackActions {
    val ids by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    return remember(ids) {
        TrackActions(
            likedIds = ids,
            onToggleLike = container::toggleLike,
            onPlayNext = container.playerConnection::playNext,
            onAddToQueue = container.playerConnection::addToQueue,
        )
    }
}
