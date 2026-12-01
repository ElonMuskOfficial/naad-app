package com.naad.music.playback

/**
 * Which bitrate to stream each song at. Every song starts at 320 kbps. Only when the CDN says that file doesn't exist
 * for a song (a 4xx even after a fresh link, see [StreamLoadErrorPolicy]) does that one song step down to 160, then 96.
 *
 * A step-down is remembered for that song only, and only as long as its resolved link would be (the same expiring
 * cache), so it never spreads to other songs and the next play after it expires tries 320 again. Network trouble,
 * timeouts and server errors never step down: they don't come through here at all.
 */
class StreamQuality(
    ttlMs: Long = 5 * 60_000L,
    now: () -> Long = System::currentTimeMillis,
) {
    private val levels = ExpiringCache<String, Int>(ttlMs, maxEntries = 32, now = now)

    /** The bitrate to request for [trackId]: 320 unless it has stepped down. */
    fun kbpsFor(trackId: String): Int = LADDER[levels.get(trackId) ?: 0]

    /** Moves [trackId] one step down the ladder. False when it is already at the lowest quality. */
    fun stepDown(trackId: String): Boolean {
        val next = (levels.get(trackId) ?: 0) + 1
        if (next > LADDER.lastIndex) return false
        levels.put(trackId, next)
        return true
    }

    companion object {
        /** Best first. Below 96 kbps isn't worth playing; the song is skipped instead. */
        val LADDER = listOf(320, 160, 96)
    }
}
