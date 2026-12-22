package com.naad.music.playback

import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * The player's shuffle order (Media3's own extension point for it), with the two things a music queue needs that
 * Media3's default leaves to chance:
 * - a new list starts with the song that was picked, so every other song is still to come;
 * - an added song comes right after the song before it in the queue. The default puts it anywhere, even among the songs
 *   already played, where it would never be heard.
 *
 * [order] holds the queue indices in the order they play.
 */
@UnstableApi
internal class QueueShuffleOrder(private val order: List<Int> = emptyList(), private val random: Random = Random) : ShuffleOrder {
    private val positions = IntArray(order.size).also { for ((position, index) in order.withIndex()) it[index] = position }

    override fun getLength() = order.size
    override fun getNextIndex(index: Int) = order.getOrElse(positions[index] + 1) { C.INDEX_UNSET }
    override fun getPreviousIndex(index: Int) = order.getOrElse(positions[index] - 1) { C.INDEX_UNSET }
    override fun getFirstIndex() = order.firstOrNull() ?: C.INDEX_UNSET
    override fun getLastIndex() = order.lastOrNull() ?: C.INDEX_UNSET

    override fun cloneAndSet(insertionCount: Int, startIndex: Int) = startingAt(startIndex, insertionCount, random)

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder {
        val shifted = order.map { if (it >= insertionIndex) it + insertionCount else it }
        val at = shifted.indexOf(insertionIndex - 1) + 1
        val added = insertionIndex until insertionIndex + insertionCount
        return QueueShuffleOrder(shifted.take(at) + added + shifted.drop(at), random)
    }

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): ShuffleOrder {
        val removed = indexToExclusive - indexFrom
        return QueueShuffleOrder(
            order.filter { it !in indexFrom until indexToExclusive }.map { if (it >= indexToExclusive) it - removed else it },
            random,
        )
    }

    override fun cloneAndClear() = QueueShuffleOrder(random = random)

    companion object {
        /** [count] songs with [first] first (when it is one of them) and the rest in random order. */
        fun startingAt(first: Int, count: Int, random: Random = Random): QueueShuffleOrder {
            val rest = (0 until count).filter { it != first }.shuffled(random)
            return QueueShuffleOrder(if (first in 0 until count) listOf(first) + rest else rest, random)
        }
    }
}
