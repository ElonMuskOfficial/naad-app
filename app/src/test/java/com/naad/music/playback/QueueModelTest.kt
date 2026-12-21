package com.naad.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueModelTest {
    @Test
    fun `keys are the ids when there are no duplicates`() {
        assertEquals(listOf("a", "b", "c"), queueKeys(listOf("a", "b", "c")))
    }

    @Test
    fun `a song queued twice gets distinct keys`() {
        assertEquals(listOf("a", "b", "a#2", "a#3"), queueKeys(listOf("a", "b", "a", "a")))
    }

    @Test
    fun `keys are always unique`() {
        val keys = queueKeys(listOf("a", "a", "b", "a", "b"))
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun `an empty queue has no keys`() {
        assertTrue(queueKeys(emptyList()).isEmpty())
    }

    // rows are 100px tall in these tests
    @Test
    fun `Add to Queue goes before the autoplay songs, not after them`() {
        // [a(current), b, r1, r2] -> the new song goes at 2, before r1.
        assertEquals(2, addToQueueIndex(listOf(false, false, true, true), currentIndex = 0))
    }

    @Test
    fun `Add to Queue goes at the end when no autoplay songs follow`() {
        assertEquals(3, addToQueueIndex(listOf(false, false, false), currentIndex = 1))
    }

    @Test
    fun `autoplay songs already played don't count`() {
        // [r0, a(current), b] -> end.
        assertEquals(3, addToQueueIndex(listOf(true, false, false), currentIndex = 1))
    }

    @Test
    fun `Play Next in the queue moves a later song right after the current one`() {
        assertEquals(3, playNextTarget(currentIndex = 2, index = 6, count = 10))
    }

    @Test
    fun `Play Next has nothing to do for the current song, the next one, or bad indices`() {
        assertEquals(null, playNextTarget(currentIndex = 2, index = 3, count = 10))
        assertEquals(null, playNextTarget(currentIndex = 2, index = 2, count = 10))
        assertEquals(null, playNextTarget(currentIndex = 2, index = 1, count = 10))
        assertEquals(null, playNextTarget(currentIndex = -1, index = 4, count = 10))
        assertEquals(null, playNextTarget(currentIndex = 2, index = 10, count = 10))
    }

    @Test
    fun `upcoming songs follow the play order after the current one`() {
        // List order.
        assertEquals(listOf(3, 4), upcomingIndices(order = listOf(0, 1, 2, 3, 4), current = 2, count = 5))
        // Shuffled: songs before the current one in the list can still be to come, and later ones may have played.
        assertEquals(listOf(0, 3), upcomingIndices(order = listOf(4, 1, 2, 0, 3), current = 2, count = 5))
        // The last song in play order has nothing after it.
        assertEquals(emptyList<Int>(), upcomingIndices(order = listOf(4, 1, 2, 0, 3), current = 3, count = 5))
    }

    @Test
    fun `upcoming falls back to list order when the current song isn't in the order`() {
        assertEquals(listOf(2, 3), upcomingIndices(order = emptyList(), current = 1, count = 4))
    }

    @Test
    fun `a shuffle order starts with the current song and holds every song once`() {
        repeat(20) { seed ->
            val order = shuffleOrderFrom(current = 4, count = 10, random = kotlin.random.Random(seed))
            assertEquals(4, order.first())
            assertEquals((0 until 10).toList(), order.sorted())
        }
    }

    @Test
    fun `a shuffle order without a valid current song still holds every song`() {
        assertEquals((0 until 5).toList(), shuffleOrderFrom(-1, 5, kotlin.random.Random(1)).sorted())
    }
}
