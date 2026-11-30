package com.thethinkers.naad.playback

import com.thethinkers.naad.data.SourceError
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.FileNotFoundException

/** Retryable failures are plain IOExceptions; permanent ones are FileNotFoundException (ExoPlayer won't retry those). */
class StreamFailureTest {
    private fun retryable(error: SourceError) = !streamFailure("saavn:x", error).let { it is FileNotFoundException }

    @Test
    fun `network, rate limiting and server errors are retryable`() {
        assertTrue(retryable(SourceError.Network))
        assertTrue(retryable(SourceError.Unavailable))
        assertTrue(retryable(SourceError.Http(500)))
        assertTrue(retryable(SourceError.Http(503)))
    }

    @Test
    fun `client errors, api errors and bad payloads are permanent`() {
        assertFalse(retryable(SourceError.Http(404)))
        assertFalse(retryable(SourceError.Api("X", "no such song")))
        assertFalse(retryable(SourceError.BadPayload))
    }

    @Test
    fun `message names the track and the error`() {
        val message = streamFailure("saavn:abc", SourceError.Http(404)).message!!
        assertTrue("saavn:abc" in message && "404" in message)
    }
}
