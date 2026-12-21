package com.naad.music.ui

import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.Playlist
import com.naad.music.model.Track
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.formatDuration
import com.naad.music.ui.common.toLoadState
import com.naad.music.ui.common.userMessage
import com.naad.music.ui.designsystem.detailsText
import com.naad.music.ui.designsystem.subtitleText
import com.naad.music.ui.designsystem.titleText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UiHelpersTest {
    @Test
    fun `formats durations`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:05", formatDuration(5))
        assertEquals("4:28", formatDuration(268))
        assertEquals("59:59", formatDuration(3599))
        assertEquals("1:02:05", formatDuration(3725))
        assertEquals("0:00", formatDuration(-3))
    }

    @Test
    fun `each error has a user-facing message`() {
        assertTrue(SourceError.Network.userMessage().contains("connection"))
        assertTrue(SourceError.Unavailable.userMessage().contains("unavailable"))
        val generic = SourceError.BadPayload.userMessage()
        assertEquals(generic, SourceError.Http(500).userMessage())
        assertEquals(generic, SourceError.Api("x", "y").userMessage())
    }

    @Test
    fun `results convert to load states`() {
        assertEquals(LoadState.Loaded("v"), SourceResult.Success("v").toLoadState())
        assertEquals(LoadState.Failed(SourceError.Network), SourceResult.Failure(SourceError.Network).toLoadState())
    }

    @Test
    fun `entity text follows the design's subtitle rule`() {
        // JioSaavn's subtitle first; a song shows all its main artists; otherwise what the item is.
        val track = Track("saavn:1", "Kesariya", "Pritam, Arijit Singh", "Brahmastra", null, 268, null)
        assertEquals("Kesariya", track.titleText())
        assertEquals("Pritam, Arijit Singh", track.subtitleText())
        assertEquals("Song", track.copy(artists = "").subtitleText())

        val album = Album("saavn:2", "Brahmastra", "Pritam", "2022", null)
        assertEquals("Pritam", album.subtitleText())
        assertEquals("Hindi Film", album.copy(subtitle = "Hindi Film").subtitleText())
        assertEquals("Album · 8 songs", album.copy(artists = "", songCount = 8).subtitleText())
        assertEquals("Album", album.copy(artists = "", songCount = 1).subtitleText())
        assertEquals("Album", album.copy(artists = "").subtitleText())

        val artist = Artist("saavn:3", "Arijit Singh", null)
        assertEquals("Arijit Singh", artist.titleText())
        assertEquals("Artist", artist.subtitleText())

        assertEquals("Just Updated", Playlist("saavn:4", "Mix", 30, null, subtitle = "Just Updated").subtitleText())
        assertEquals("Playlist", Playlist("saavn:4", "Mix", 30, null).subtitleText())
    }

    @Test
    fun `appendPage adds only new items and ends at the total`() {
        val first = com.naad.music.ui.common.appendPage(emptyList(), listOf("a", "b"), total = 3) { it }
        assertEquals(listOf("a", "b"), first.items)
        assertEquals(false, first.complete)

        val second = com.naad.music.ui.common.appendPage(first.items, listOf("b", "c"), total = 3) { it }
        assertEquals(listOf("a", "b", "c"), second.items)
        assertEquals(true, second.complete)
    }

    @Test
    fun `appendPage ends a list whose next page repeats it, even below the total`() {
        val repeat = com.naad.music.ui.common.appendPage(listOf("a", "b"), listOf("a", "b"), total = 5_000) { it }
        assertEquals(listOf("a", "b"), repeat.items)
        assertEquals(true, repeat.complete)
    }

    @Test
    fun `play counts are short`() {
        assertEquals("215.1M plays", com.naad.music.ui.common.formatPlayCount(215_189_082))
        assertEquals("12.3K plays", com.naad.music.ui.common.formatPlayCount(12_345))
        assertEquals("1.2M plays", com.naad.music.ui.common.formatPlayCount(1_234_567))
        assertEquals("2B plays", com.naad.music.ui.common.formatPlayCount(2_000_000_000))
        assertEquals("999 plays", com.naad.music.ui.common.formatPlayCount(999))
        assertEquals("1 play", com.naad.music.ui.common.formatPlayCount(1))
    }

    @Test
    fun `release dates read as a day, month and year`() {
        assertEquals("Released 6 Oct 2022", com.naad.music.ui.common.formatReleaseDate("2022-10-06"))
        assertEquals("Released 2022", com.naad.music.ui.common.formatReleaseDate("2022"))
        assertEquals("Released soon", com.naad.music.ui.common.formatReleaseDate("soon"))
    }

    @Test
    fun `song details skip a composer who is the artist and anything missing`() {
        val track = Track("saavn:a", "T", "Pritam", null, null, 0, null, playCount = 215_189_082, label = "Sony Music", releaseDate = "2022-10-06", composer = "Pritam")
        assertEquals("Sony Music · Released 6 Oct 2022 · 215.1M plays", track.detailsText())
        assertNull(Track("saavn:b", "T", "", null, null, 0, null).detailsText())
    }

    @Test
    fun `saved qualities the app doesn't offer fall back to the best`() {
        assertEquals(160, com.naad.music.data.SettingsStore.validKbps(160))
        assertEquals(320, com.naad.music.data.SettingsStore.validKbps(12))
    }
}
