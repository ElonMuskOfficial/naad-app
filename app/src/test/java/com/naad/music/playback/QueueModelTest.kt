package com.naad.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueModelTest {
    @Test
    fun `Add to Queue goes before the autoplay songs, not after them`() {
        // [a(current), b, r1, r2] -> the new song goes at 2, before r1.
        assertEquals(2, addToQueueIndex(listOf(false, false, true, true), order = listOf(0, 1, 2, 3), current = 0))
    }

    @Test
    fun `Add to Queue goes at the end when no autoplay songs follow`() {
        assertEquals(3, addToQueueIndex(listOf(false, false, false), order = listOf(0, 1, 2), current = 1))
    }

    @Test
    fun `autoplay songs already played don't count`() {
        // [r0, a(current), b] -> end.
        assertEquals(3, addToQueueIndex(listOf(true, false, false), order = listOf(0, 1, 2), current = 1))
    }

    @Test
    fun `with shuffle on, Add to Queue goes before the autoplay songs in play order`() {
        // Plays 2(current), 0, then r3, r1: the new song goes right after song 0.
        assertEquals(1, addToQueueIndex(listOf(false, true, false, true), order = listOf(2, 0, 3, 1), current = 2))
        // No autoplay songs: after the last one to play.
        assertEquals(1, addToQueueIndex(listOf(false, false, false), order = listOf(2, 1, 0), current = 2))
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
}
