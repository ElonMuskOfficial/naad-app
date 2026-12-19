package com.naad.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamQualityTest {
    private var clock = 0L
    private val quality = StreamQuality(ttlMs = 1_000) { clock }

    @Test
    fun `every song starts at 320`() {
        assertEquals(320, quality.kbpsFor("saavn:a"))
    }

    @Test
    fun `steps down 320 to 160 to 96, then refuses`() {
        assertTrue(quality.stepDown("saavn:a"))
        assertEquals(160, quality.kbpsFor("saavn:a"))
        assertTrue(quality.stepDown("saavn:a"))
        assertEquals(96, quality.kbpsFor("saavn:a"))
        assertFalse(quality.stepDown("saavn:a"))
        assertEquals(96, quality.kbpsFor("saavn:a"))
    }

    @Test
    fun `a step down applies to that song only`() {
        quality.stepDown("saavn:a")
        assertEquals(320, quality.kbpsFor("saavn:b"))
    }

    @Test
    fun `a stepped-down song goes back to 320 once it expires`() {
        quality.stepDown("saavn:a")
        clock = 999
        assertEquals(160, quality.kbpsFor("saavn:a"))
        clock = 1_000
        assertEquals(320, quality.kbpsFor("saavn:a"))
    }

    @Test
    fun `songs start at the chosen quality`() {
        var chosen = 160
        val q = StreamQuality(ttlMs = 1_000, now = { clock }, preferredKbps = { chosen })
        assertEquals(160, q.kbpsFor("a"))
        chosen = 48
        assertEquals(48, q.kbpsFor("b"))
    }

    @Test
    fun `a missing file steps down from the choice to 96, and a choice below 96 doesn't step at all`() {
        val from160 = StreamQuality(ttlMs = 1_000, now = { clock }, preferredKbps = { 160 })
        assertEquals(true, from160.stepDown("a"))
        assertEquals(96, from160.kbpsFor("a"))
        assertEquals(false, from160.stepDown("a"))

        val low = StreamQuality(ttlMs = 1_000, now = { clock }, preferredKbps = { 48 })
        assertEquals(false, low.stepDown("a"))
        assertEquals(48, low.kbpsFor("a"))
    }

    @Test
    fun `a choice the ladder doesn't have starts at the best`() {
        assertEquals(320, StreamQuality(preferredKbps = { 999 }).kbpsFor("a"))
    }
}
