package com.sahaj.naad.playback

import com.sahaj.naad.model.Track
import kotlin.math.roundToInt

/** One row of the Up next list. [key] is unique even if the same song is queued twice. */
data class QueueItem(val key: String, val track: Track)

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
