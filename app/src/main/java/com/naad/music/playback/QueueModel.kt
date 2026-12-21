package com.naad.music.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.naad.music.model.Track

/**
 * One row of the Up next list. [key] is unique even if the same song is queued twice. [autoplay] marks a song the radio
 * added after the user's own queue; [stationId] is the station that picked it (kept so Undo can put it back as it was).
 */
data class QueueItem(val key: String, val track: Track, val autoplay: Boolean = false, val stationId: String? = null)

/**
 * Where "Play Next" in the queue moves the song at [index]: right after the current song. Null when there is nothing
 * to move: the song is the current one or already next, or an index is out of range.
 */
fun playNextTarget(currentIndex: Int, index: Int, count: Int): Int? {
    if (currentIndex !in 0 until count || index !in 0 until count) return null
    val target = currentIndex + 1
    return if (index > target) target else null
}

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

/** A shuffle order for [count] songs that starts with [current], the rest in random order (see `ShuffleFromCurrent`). */
fun shuffleOrderFrom(current: Int, count: Int, random: kotlin.random.Random): IntArray {
    if (current !in 0 until count) return (0 until count).shuffled(random).toIntArray()
    return (intArrayOf(current) + (0 until count).filter { it != current }.shuffled(random))
}
