package com.thethinkers.naad.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/** A CDN 4xx refreshes the link once and then gives up; other statuses keep Media3's default (retry). */
class StreamLoadErrorPolicyTest {
    @Test
    fun `first 4xx refreshes the link and retries`() {
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(403, errorCount = 1))
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(404, errorCount = 1))
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(410, errorCount = 1))
    }

    @Test
    fun `a second 4xx gives up so the service can skip the song`() {
        assertEquals(CdnErrorAction.GiveUp, cdnErrorAction(403, errorCount = 2))
        assertEquals(CdnErrorAction.GiveUp, cdnErrorAction(404, errorCount = 5))
    }

    @Test
    fun `timeouts, rate limiting and server errors keep retrying`() {
        assertEquals(CdnErrorAction.Default, cdnErrorAction(408, errorCount = 3))
        assertEquals(CdnErrorAction.Default, cdnErrorAction(429, errorCount = 3))
        assertEquals(CdnErrorAction.Default, cdnErrorAction(500, errorCount = 3))
        assertEquals(CdnErrorAction.Default, cdnErrorAction(503, errorCount = 1))
    }
}
