package com.thethinkers.naad.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The session only accepts `saavn:` media ids from controllers; anything else would be fetched as a raw URL. */
class PlayableMediaIdTest {
    @Test
    fun `saavn ids are playable`() {
        assertTrue(isPlayableMediaId("saavn:abc123"))
    }

    @Test
    fun `other URIs and empty ids are rejected`() {
        assertFalse(isPlayableMediaId("https://example.com/track.mp4"))
        assertFalse(isPlayableMediaId("file:///sdcard/a.mp3"))
        assertFalse(isPlayableMediaId("content://media/external/audio/1"))
        assertFalse(isPlayableMediaId(""))
        assertFalse(isPlayableMediaId("saavn:"))
        assertFalse(isPlayableMediaId("saavn:  "))
        assertFalse(isPlayableMediaId("SAAVN:abc"))
    }
}
