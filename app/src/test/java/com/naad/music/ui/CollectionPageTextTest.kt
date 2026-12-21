package com.naad.music.ui

import com.naad.music.ui.designsystem.collectionInfoText
import com.naad.music.ui.designsystem.followersText
import com.naad.music.ui.designsystem.heroLine
import com.naad.music.ui.designsystem.shortCount
import com.naad.music.ui.designsystem.songCountText
import com.naad.music.ui.designsystem.totalLengthText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The album, playlist and artist hero lines, as the design writes them. */
class CollectionPageTextTest {
    @Test
    fun `total length is rounded to the minute`() {
        assertEquals("33 min", totalLengthText(1955)) // Saiyaara: 32 min 35 s
        assertEquals("4 hr 11 min", totalLengthText(15049))
        assertEquals("2 hr", totalLengthText(7200))
        assertEquals("1 min", totalLengthText(10))
        assertNull(totalLengthText(0))
    }

    @Test
    fun `counts are cut to one decimal, never rounded up`() {
        assertEquals("110.8M", shortCount(110_892_833))
        assertEquals("266.9K", shortCount(266_950))
        assertEquals("1M", shortCount(1_000_400))
        assertEquals("2.1B", shortCount(2_190_000_000))
        assertEquals("950", shortCount(950))
        assertEquals("110.8M Followers", followersText(110_892_833))
        assertEquals("1 Follower", followersText(1))
    }

    @Test
    fun `info line leaves out what is unknown`() {
        assertEquals("Album · 2025 · 7 songs · 33 min", collectionInfoText("Album", "2025", 7, 1955))
        assertEquals("Playlist · 50 songs · 4 hr 10 min", collectionInfoText("Playlist", null, 50, 15_000))
        assertEquals("Album · 1 song", collectionInfoText("Album", "", 1, 0))
        assertEquals("1 song", songCountText(1))
    }

    @Test
    fun `hero line joins the known parts`() {
        assertEquals("JioSaavn · 266.9K Followers", heroLine("JioSaavn", followersText(266_950)))
        assertEquals("Artist", heroLine("Artist", null))
        assertNull(heroLine(null, " "))
    }
}
