package com.sahaj.naad.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sahaj.naad.AppContainer
import com.sahaj.naad.model.Track

/** What a track list needs to draw and flip heart buttons. */
@Stable
class Likes(private val ids: Set<String>, private val onToggle: (Track) -> Unit) {
    fun isLiked(track: Track): Boolean = track.id in ids
    fun toggle(track: Track) = onToggle(track)
}

@Composable
fun rememberLikes(container: AppContainer): Likes {
    val ids by container.likedSongs.likedIds.collectAsStateWithLifecycle()
    return remember(ids) { Likes(ids, container::toggleLike) }
}
