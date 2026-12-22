package com.naad.music.playback

import androidx.media3.common.C
import androidx.media3.exoplayer.source.ShuffleOrder
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class QueueShuffleOrderTest {
    /** The indices in the order they play; also checks that going back gives the same order reversed. */
    private fun ShuffleOrder.played(): List<Int> {
        val forward = generateSequence(firstIndex.takeIf { it != C.INDEX_UNSET }) { i -> getNextIndex(i).takeIf { it != C.INDEX_UNSET } }.toList()
        val back = generateSequence(lastIndex.takeIf { it != C.INDEX_UNSET }) { i -> getPreviousIndex(i).takeIf { it != C.INDEX_UNSET } }.toList()
        assertEquals(forward.reversed(), back)
        assertEquals(length, forward.size)
        return forward
    }

    @Test
    fun `a new list starts with the picked song and holds every song once`() {
        repeat(20) { seed ->
            val order = QueueShuffleOrder(random = Random(seed)).cloneAndSet(10, 4).played()
            assertEquals(4, order.first())
            assertEquals((0 until 10).toList(), order.sorted())
        }
    }

    @Test
    fun `without a picked song every song is still there`() {
        assertEquals((0 until 5).toList(), QueueShuffleOrder.startingAt(C.INDEX_UNSET, 5).played().sorted())
    }

    @Test
    fun `added songs play right after the song before them in the queue`() {
        // Play Next on song 2 (the current one): the two new songs are next, the rest keep their order.
        assertEquals(listOf(4, 2, 3, 0, 1), QueueShuffleOrder(listOf(3, 2, 0, 1)).cloneAndInsert(3, 1).played())
        assertEquals(listOf(1, 2, 3, 0), QueueShuffleOrder(listOf(1, 0)).cloneAndInsert(2, 2).played())
    }

    @Test
    fun `songs added at the front of the queue play first`() {
        assertEquals(listOf(0, 2, 1), QueueShuffleOrder(listOf(1, 0)).cloneAndInsert(0, 1).played())
    }

    @Test
    fun `removing songs keeps the order of the others`() {
        assertEquals(listOf(2, 0, 1), QueueShuffleOrder(listOf(4, 2, 0, 1, 3)).cloneAndRemove(1, 3).played())
    }

    @Test
    fun `an emptied queue has no order`() {
        assertEquals(emptyList<Int>(), QueueShuffleOrder(listOf(1, 0)).cloneAndClear().played())
    }
}
