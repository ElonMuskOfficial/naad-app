package com.thethinkers.naad.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackErrorsTest {
    @Test
    fun `names the song and says it is skipping when there is a next one`() {
        assertEquals(
            "Couldn't play “Kesariya”, skipping to the next one.",
            PlaybackErrors.message("Kesariya", hasNext = true),
        )
    }

    @Test
    fun `on the last song it just reports the failure`() {
        assertEquals("Couldn't play “Kesariya”.", PlaybackErrors.message("Kesariya", hasNext = false))
    }

    @Test
    fun `a missing or blank title falls back to a generic subject`() {
        assertEquals("Couldn't play that song.", PlaybackErrors.message(null, hasNext = false))
        assertEquals("Couldn't play that song, skipping to the next one.", PlaybackErrors.message("  ", hasNext = true))
    }
}
