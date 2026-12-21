package com.naad.music.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naad.music.AppContainer
import com.naad.music.data.library.Library
import com.naad.music.model.Track

/**
 * What a song row can do beyond playing: like it, queue it, start a radio from it, or add it to one of the user's
 * playlists ([library]; null where there is none, such as tests).
 */
@Stable
class TrackActions(
    private val likedIds: Set<String>,
    private val onToggleLike: (Track) -> Unit,
    private val onPlayNext: (Track) -> Unit,
    private val onAddToQueue: (Track) -> Unit,
    private val onStartRadio: (Track) -> Unit,
    val library: Library? = null,
) {
    fun isLiked(track: Track): Boolean = track.id in likedIds
    fun toggleLike(track: Track) = onToggleLike(track)
    fun playNext(track: Track) = onPlayNext(track)
    fun addToQueue(track: Track) = onAddToQueue(track)
    fun startRadio(track: Track) = onStartRadio(track)
}

@Composable
fun rememberTrackActions(container: AppContainer): TrackActions {
    val ids by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    return remember(ids) {
        TrackActions(
            likedIds = ids,
            onToggleLike = { track ->
                // Liking a song autoplay added also tells its station, which then picks more like it.
                if (track.id !in ids) container.playerConnection.radioFeedback(track.id, like = true)
                container.toggleLike(track)
            },
            onPlayNext = container.playerConnection::playNext,
            onAddToQueue = container.playerConnection::addToQueue,
            // A radio keeps playing by way of autoplay, so starting one turns the Up next switch back on.
            onStartRadio = { track ->
                container.settings.setAutoplay(true)
                container.playerConnection.startRadio(track)
            },
            library = container.library,
        )
    }
}
