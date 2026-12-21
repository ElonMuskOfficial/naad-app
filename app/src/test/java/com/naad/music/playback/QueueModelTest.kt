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
}
