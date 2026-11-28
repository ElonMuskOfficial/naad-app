package com.sahaj.naad.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackPositionTest {
    @Test
    fun `fraction is position over duration`() {
        assertEquals(0f, PlaybackPosition(0, 200_000).fraction, 0f)
        assertEquals(0.25f, PlaybackPosition(50_000, 200_000).fraction, 0.0001f)
        assertEquals(1f, PlaybackPosition(200_000, 200_000).fraction, 0f)
    }

    @Test
    fun `fraction is clamped to the 0 to 1 range`() {
        assertEquals(1f, PlaybackPosition(250_000, 200_000).fraction, 0f)
        assertEquals(0f, PlaybackPosition(-5, 200_000).fraction, 0f)
    }

    @Test
    fun `fraction is zero while the duration is unknown`() {
        assertEquals(0f, PlaybackPosition(30_000, 0).fraction, 0f)
        assertEquals(0f, PlaybackPosition(30_000, -1).fraction, 0f)
    }
}
