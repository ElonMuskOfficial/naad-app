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
}
