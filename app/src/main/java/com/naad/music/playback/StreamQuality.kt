package com.naad.music.playback

/**
 * Which bitrate to stream each song at. Every song starts at [preferredKbps] (the user's choice for the current network,
 * 320 kbps by default). Only when the CDN says that file doesn't exist for a song (a 4xx even after a fresh link, see
 * [StreamLoadErrorPolicy]) does that one song step down the ladder, as far as 96 kbps (or no further than the choice
 * itself, if it is lower).
 *
 * A step-down is remembered for that song only, and only as long as its resolved link would be (the same expiring
 * cache), so it never spreads to other songs and the next play after it expires tries 320 again. Network trouble,
 * timeouts and server errors never step down: they don't come through here at all.
 */
class StreamQuality(
    ttlMs: Long = 5 * 60_000L,
    private val preferredKbps: () -> Int = { LADDER.first() },
    // Last, so a trailing lambda (tests pass a clock that way) is always the clock.
    now: () -> Long = System::currentTimeMillis,
) {
    /** How many steps below the preferred bitrate each song has gone. */
    private val steps = ExpiringCache<String, Int>(ttlMs, maxEntries = 32, now = now)

    /** The bitrate to request for [trackId]: the preferred one unless the song has stepped down. */
    fun kbpsFor(trackId: String): Int {
        val start = startIndex()
        return LADDER[(start + (steps.get(trackId) ?: 0)).coerceAtMost(lowestIndex(start))]
    }

    /** Moves [trackId] one step down the ladder. False when it is already at the lowest allowed quality. */
    fun stepDown(trackId: String): Boolean {
        val start = startIndex()
        val next = (steps.get(trackId) ?: 0) + 1
        if (start + next > lowestIndex(start)) return false
        steps.put(trackId, next)
        return true
    }

    private fun startIndex(): Int = LADDER.indexOf(preferredKbps()).takeIf { it >= 0 } ?: 0

    /** Step-downs stop at 96 kbps; a lower choice is played as chosen, with nowhere further to go. */
    private fun lowestIndex(start: Int): Int = maxOf(start, LADDER.indexOf(FLOOR_KBPS))

    companion object {
        /** Best first; the same choices Settings offers. */
        val LADDER = listOf(320, 160, 96, 48)

        /** Below this a missing file isn't worth stepping down to: the song is skipped instead. */
        const val FLOOR_KBPS = 96
    }
}
