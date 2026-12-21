package com.naad.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    @Test
    fun `a new timer is off`() {
        val timer = SleepTimer()
        assertNull(timer.state)
        assertNull(timer.remainingMs(1_000))
        assertFalse(timer.isDue(1_000))
    }

    @Test
    fun `counts down from the chosen minutes and is due when it reaches zero`() {
        val timer = SleepTimer()
        timer.start(15, nowElapsedMs = 10_000)

        assertEquals(SleepTimerState(15, 10_000 + 15 * 60_000L), timer.state)
        assertEquals(15 * 60_000L, timer.remainingMs(10_000))
        assertEquals(60_000L, timer.remainingMs(10_000 + 14 * 60_000L))
        assertFalse(timer.isDue(10_000 + 15 * 60_000L - 1))
        assertTrue(timer.isDue(10_000 + 15 * 60_000L))
        // Late (the phone slept past it): still due, never negative.
        assertEquals(0L, timer.remainingMs(10_000 + 20 * 60_000L))
        assertTrue(timer.isDue(10_000 + 20 * 60_000L))
    }

    @Test
    fun `starting again replaces the running timer, and cancel turns it off`() {
        val timer = SleepTimer()
        timer.start(60, nowElapsedMs = 0)
        timer.start(30, nowElapsedMs = 5_000)
        assertEquals(30 * 60_000L, timer.remainingMs(5_000))

        timer.cancel()
        assertNull(timer.state)
        assertFalse(timer.isDue(Long.MAX_VALUE / 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `zero minutes is not a timer`() {
        SleepTimer().start(0, nowElapsedMs = 0)
    }

    @Test
    fun `labels and time left read the way the sheet shows them`() {
        assertEquals(listOf("15 minutes", "30 minutes", "45 minutes", "60 minutes", "2 hours"), SLEEP_TIMER_CHOICES.map(::sleepTimerLabel))
        assertEquals("30:00 left", sleepTimerRemainingText(30 * 60_000L))
        assertEquals("29:59 left", sleepTimerRemainingText(30 * 60_000L - 1_000))
        assertEquals("0:01 left", sleepTimerRemainingText(1))
        assertEquals("1:05:09 left", sleepTimerRemainingText((3600 + 5 * 60 + 9) * 1000L))
        assertEquals("0:00 left", sleepTimerRemainingText(-5))
    }
}
