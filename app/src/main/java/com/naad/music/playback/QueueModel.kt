package com.naad.music.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.naad.music.model.Track
import kotlin.math.roundToInt

/**
 * One row of the Up next list. [key] is unique even if the same song is queued twice. [autoplay] marks a song the radio
 * added after the user's own queue; [stationId] is the station that picked it (kept so Undo can put it back as it was).
 */
data class QueueItem(val key: String, val track: Track, val autoplay: Boolean = false, val stationId: String? = null)

/**
 * Where "Add to Queue" puts a song: after the user's own songs, before the radio songs that follow the current one.
 * A user wouldn't expect their song to wait behind a whole batch of autoplay songs. [autoplay] is per queue index.
 */
fun addToQueueIndex(autoplay: List<Boolean>, currentIndex: Int): Int {
    val firstRadio = (currentIndex + 1 until autoplay.size).firstOrNull { autoplay[it] }
    return firstRadio ?: autoplay.size
}

/**
 * Stable, unique list keys for a queue: the track id, plus an occurrence number from the second copy
 * on (`saavn:a`, `saavn:a#2`, ...). Keys follow the song when it is moved, which is what lets the
 * list animate a reorder instead of redrawing it.
 */
fun queueKeys(ids: List<String>): List<String> {
    val seen = HashMap<String, Int>()
    return ids.map { id ->
        val n = (seen[id] ?: 0) + 1
        seen[id] = n
        if (n == 1) id else "$id#$n"
    }
}

/**
 * Where a row being dragged should sit, given where it started and how far it has been dragged.
 * Rows have a fixed height, so the row's top edge divided by the height, rounded, is its slot.
 */
fun dragTargetIndex(startIndex: Int, totalDragPx: Float, rowHeightPx: Float, itemCount: Int): Int {
    if (itemCount <= 0 || rowHeightPx <= 0f) return 0
    val slot = ((startIndex * rowHeightPx + totalDragPx) / rowHeightPx).roundToInt()
    return slot.coerceIn(0, itemCount - 1)
}

/**
 * The queue's indices in playback order, from Media3's [Timeline]: list order, or the shuffled order when [shuffle]
 * is on. Stops at the end rather than wrapping round, so swiping the mini player stops at the last song.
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
