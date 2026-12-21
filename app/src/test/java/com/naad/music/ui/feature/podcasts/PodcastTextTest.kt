package com.naad.music.ui.feature.podcasts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PodcastTextTest {
    @Test
    fun `formats follower counts`() {
        assertEquals("6.9K Followers", followersText(6854))
        assertEquals("19K Followers", followersText(19420))
        assertEquals("250 Followers", followersText(250))
        assertEquals("1 Follower", followersText(1))
        assertEquals("0 Followers", followersText(0))
        assertEquals("2.5M Followers", followersText(2_500_000))
        assertEquals("1K Followers", followersText(1_000))
    }

    @Test
    fun `show meta line names seasons only when there are several`() {
        assertEquals("Podcast · 2 seasons · 15 episodes", showMetaLine(2, 15))
        assertEquals("Podcast · 15 episodes", showMetaLine(1, 15))
        assertEquals("Podcast · 1 episode", showMetaLine(0, 1))
        assertEquals("Podcast · 3 seasons", showMetaLine(3, null))
        assertEquals("Podcast", showMetaLine(1, 0))
    }

    @Test
    fun `episode meta line has the date and the length`() {
        assertEquals("30 Sep 2025 · 12 min", episodeMetaLine("2025-09-30", 690))
        assertEquals("30 Sep 2025 · 11 min", episodeMetaLine("2025-09-30", 660))
        assertEquals("1 Jan 2024 · 1 hr 5 min", episodeMetaLine("2024-01-01", 3900))
        assertEquals("1 hr", episodeMetaLine(null, 3600))
        assertEquals("1 min", episodeMetaLine("", 10))
        assertEquals("2025", episodeMetaLine("2025", 0))
        assertEquals("", episodeMetaLine(null, 0))
    }

    @Test
    fun `older episodes load newest first from oldest-first pages`() {
        // 45 episodes, the newest 20 loaded: the 25 left are oldest-first positions 0..24; the newest (24) is on page 2.
        assertEquals(2, olderEpisodesPage(total = 45, loaded = 20, pageSize = 20))
        // Page 2 added positions 24..20; the 20 left are all on page 1.
        assertEquals(1, olderEpisodesPage(total = 45, loaded = 25, pageSize = 20))
        assertEquals(1, olderEpisodesPage(total = 21, loaded = 20, pageSize = 20))
        assertEquals(3, olderEpisodesPage(total = 61, loaded = 20, pageSize = 20))
        assertNull(olderEpisodesPage(total = 15, loaded = 15, pageSize = 20))
        assertNull(olderEpisodesPage(total = 15, loaded = 20, pageSize = 20))
        assertNull(olderEpisodesPage(total = null, loaded = 20, pageSize = 20))
    }
}
