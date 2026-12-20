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
    fun `no drag keeps the row in place`() {
        assertEquals(3, dragTargetIndex(startIndex = 3, totalDragPx = 0f, rowHeightPx = 100f, itemCount = 10))
    }

    @Test
    fun `dragging past half a row moves to the next slot`() {
        assertEquals(3, dragTargetIndex(3, 49f, 100f, 10))
        assertEquals(4, dragTargetIndex(3, 51f, 100f, 10))
        assertEquals(5, dragTargetIndex(3, 180f, 100f, 10))
    }

    @Test
    fun `dragging up works the same way`() {
        assertEquals(3, dragTargetIndex(3, -49f, 100f, 10))
        assertEquals(2, dragTargetIndex(3, -51f, 100f, 10))
        assertEquals(0, dragTargetIndex(3, -300f, 100f, 10))
    }

    @Test
    fun `the target is clamped to the list`() {
        assertEquals(0, dragTargetIndex(2, -5_000f, 100f, 10))
        assertEquals(9, dragTargetIndex(2, 5_000f, 100f, 10))
    }

    @Test
    fun `degenerate input returns slot 0`() {
        assertEquals(0, dragTargetIndex(0, 50f, 100f, 0))
        assertEquals(0, dragTargetIndex(3, 50f, 0f, 10))
    }

    // --- Add to Queue order (bug 2) ---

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
}
