package com.naad.music.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.naad.music.model.Track

/**
 * One row of the Up next list. [key] is this entry's own ([QueueBuilder.key]), even if the same song is queued twice.
 * [autoplay] marks a song the radio added after the user's own queue; [stationId] is the station that picked it (kept so Undo can put it back as it was).
 */
data class QueueItem(val key: String, val track: Track, val autoplay: Boolean = false, val stationId: String? = null)

/**
 * The queue index where "Add to Queue" puts a song: it plays after the user's own songs, before the radio songs still to
 * come. A user wouldn't expect their song to wait behind a whole batch of autoplay songs. [autoplay] is per queue index;
 * [order] is the play order ([playOrder]), so this holds with Shuffle on too: a song plays right after the one before it
 * in the queue ([QueueShuffleOrder]).
 */
fun addToQueueIndex(autoplay: List<Boolean>, order: List<Int>, current: Int): Int {
    val upcoming = order.indexOf(current) + 1 until order.size
    val radioFrom = upcoming.firstOrNull { autoplay[order[it]] } ?: order.size
    return order[radioFrom - 1] + 1
}

/**
 * The queue's indices in playback order, from Media3's [Timeline]: list order, or the shuffled order when [shuffle]
 * is on. Stops at the end rather than wrapping round.
 */
fun playOrder(timeline: Timeline, shuffle: Boolean): List<Int> {
    if (timeline.isEmpty) return emptyList()
    val order = ArrayList<Int>(timeline.windowCount)
    var index = timeline.getFirstWindowIndex(shuffle)
    while (index != C.INDEX_UNSET && order.size < timeline.windowCount) {
        order += index
        index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
    }
    return order
}

/**
 * The queue indices still to play after [current], in [order] (the play order from [playOrder]: list order, or
 * Media3's shuffled order). Falls back to list order after [current] if [current] isn't in [order].
 */
fun upcomingIndices(order: List<Int>, current: Int, count: Int): List<Int> {
    val at = order.indexOf(current)
    return if (at >= 0) order.subList(at + 1, order.size).toList() else (current + 1 until count).toList()
}
