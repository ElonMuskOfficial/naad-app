package com.naad.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * A CDN 4xx refreshes the link once, then each further 4xx steps the song's bitrate down; other statuses keep
 * Media3's default (retry at the same bitrate), so they can never lower the quality.
 */
class StreamLoadErrorPolicyTest {
    @Test
    fun `first 4xx refreshes the link and retries`() {
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(403, errorCount = 1))
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(404, errorCount = 1))
        assertEquals(CdnErrorAction.RefreshAndRetry, cdnErrorAction(410, errorCount = 1))
    }

    @Test
    fun `a 4xx after a fresh link steps the bitrate down`() {
        assertEquals(CdnErrorAction.StepDown, cdnErrorAction(404, errorCount = 2))
        assertEquals(CdnErrorAction.StepDown, cdnErrorAction(403, errorCount = 3))
        assertEquals(CdnErrorAction.StepDown, cdnErrorAction(404, errorCount = 5))
    }

    @Test
    fun `timeouts, rate limiting and server errors never step down`() {
        for (count in 1..6) {
            assertEquals(CdnErrorAction.Default, cdnErrorAction(408, errorCount = count))
            assertEquals(CdnErrorAction.Default, cdnErrorAction(429, errorCount = count))
            assertEquals(CdnErrorAction.Default, cdnErrorAction(500, errorCount = count))
            assertEquals(CdnErrorAction.Default, cdnErrorAction(503, errorCount = count))
        }
    }
}
