package com.thethinkers.naad.ui

import com.thethinkers.naad.data.SourceError
import com.thethinkers.naad.data.SourceResult
import com.thethinkers.naad.model.Album
import com.thethinkers.naad.model.Artist
import com.thethinkers.naad.model.Playlist
import com.thethinkers.naad.model.Track
import com.thethinkers.naad.ui.common.LoadState
import com.thethinkers.naad.ui.common.formatDuration
import com.thethinkers.naad.ui.common.toLoadState
import com.thethinkers.naad.ui.common.userMessage
import com.thethinkers.naad.ui.designsystem.subtitleText
import com.thethinkers.naad.ui.designsystem.titleText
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
    fun `entity text`() {
        val track = Track("saavn:1", "Kesariya", "Pritam, Arijit Singh", "Brahmastra", null, 268, null)
        assertEquals("Kesariya", track.titleText())
        assertEquals("Pritam, Arijit Singh", track.subtitleText())
        assertNull(track.copy(artists = "").subtitleText())

        val album = Album("saavn:2", "Brahmastra", "Pritam", "2022", null)
        assertEquals("Pritam · 2022", album.subtitleText())
        assertEquals("2022", album.copy(artists = "").subtitleText())
        assertNull(album.copy(artists = "", year = null).subtitleText())

        val artist = Artist("saavn:3", "Arijit Singh", null)
        assertEquals("Arijit Singh", artist.titleText())
        assertEquals("Artist", artist.subtitleText())

        assertEquals("30 songs", Playlist("saavn:4", "Mix", 30, null).subtitleText())
        assertEquals("1 song", Playlist("saavn:4", "Mix", 1, null).subtitleText())
        assertEquals("Playlist", Playlist("saavn:4", "Mix", null, null).subtitleText())
    }
}
