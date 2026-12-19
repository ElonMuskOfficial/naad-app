package com.naad.music.playback

/**
 * Tiny in-memory cache with a TTL. Never persisted. It exists because ExoPlayer re-opens the data
 * source on seeks and retries, and each open would otherwise cost a `song.getDetails` call.
 */
class ExpiringCache<K : Any, V : Any>(
    private val ttlMs: Long,
    private val maxEntries: Int = 8,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private class Entry<V>(val value: V, val expiresAt: Long)

    private val entries = LinkedHashMap<K, Entry<V>>()

    @Synchronized
    fun get(key: K): V? {
        val entry = entries[key] ?: return null
        if (now() >= entry.expiresAt) {
            entries.remove(key)
            return null
        }
        return entry.value
    }

    /** Forgets everything (the streaming quality changed, so every resolved link is for the wrong bitrate). */
    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun remove(key: K) {
        entries.remove(key)
    }

    @Synchronized
    fun put(key: K, value: V) {
        entries.remove(key)
        entries[key] = Entry(value, now() + ttlMs)
        while (entries.size > maxEntries) {
            entries.remove(entries.keys.first())
        }
    }
}
