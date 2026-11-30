package com.thethinkers.naad.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpiringCacheTest {
    private var clock = 0L
    private fun cache(ttlMs: Long = 1_000, maxEntries: Int = 8) = ExpiringCache<String, String>(ttlMs, maxEntries) { clock }

    @Test
    fun `returns a value until it expires`() {
        val cache = cache(ttlMs = 1_000)
        cache.put("a", "1")

        clock = 999
        assertEquals("1", cache.get("a"))
        clock = 1_000
        assertNull(cache.get("a"))
    }

    @Test
    fun `a miss returns null`() {
        assertNull(cache().get("nope"))
    }

    @Test
    fun `putting again refreshes the expiry`() {
        val cache = cache(ttlMs = 1_000)
        cache.put("a", "1")
        clock = 900
        cache.put("a", "2")
        clock = 1_500

        assertEquals("2", cache.get("a"))
    }

    @Test
    fun `remove forgets an entry and ignores a missing key`() {
        val cache = cache()
        cache.put("a", "1")
        cache.put("b", "2")

        cache.remove("a")
        cache.remove("nope")

        assertNull(cache.get("a"))
        assertEquals("2", cache.get("b"))
    }

    @Test
    fun `evicts the oldest entry beyond maxEntries`() {
        val cache = cache(maxEntries = 2)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.put("c", "3")

        assertNull(cache.get("a"))
        assertEquals("2", cache.get("b"))
        assertEquals("3", cache.get("c"))
    }
}
