package com.naad.music.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bug 10 of the 2026-12-20 queue audit: with repeat-all, a queue where nothing plays looped forever. */
class ErrorStreakTest {
    @Test
    fun `skipping stops once every song of the queue has failed`() {
        val streak = ErrorStreak()
        assertTrue(streak.failed(3))
        assertTrue(streak.failed(3))
        assertFalse(streak.failed(3))
    }

    @Test
    fun `a one-song queue doesn't retry itself`() {
        assertFalse(ErrorStreak().failed(1))
    }

    @Test
    fun `a song that plays starts the count again`() {
        val streak = ErrorStreak()
        streak.failed(2)
        streak.reset()
        assertTrue(streak.failed(2))
    }
}
