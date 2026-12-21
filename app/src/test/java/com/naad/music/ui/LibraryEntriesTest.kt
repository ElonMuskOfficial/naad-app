package com.naad.music.ui

import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKind
import com.naad.music.data.library.UserPlaylist
import com.naad.music.model.Track
import com.naad.music.ui.designsystem.addedMessage
import com.naad.music.ui.feature.library.BuiltInRow
import com.naad.music.ui.feature.library.LibraryEntry
import com.naad.music.ui.feature.library.LibraryFilter
import com.naad.music.ui.feature.library.builtInRows
import com.naad.music.ui.feature.library.libraryEntries
import com.naad.music.ui.feature.library.pageSubtitle
import com.naad.music.ui.feature.library.playlistSubtitle
import com.naad.music.ui.feature.library.subtitleText
import com.naad.music.ui.feature.library.totalLengthText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LibraryEntriesTest {
    private val roadTrip = UserPlaylist(1, "Road Trip", 18, emptyList())
    private val romance = SavedItem("saavn:p1", SavedKind.Playlist, "Best Of Romance - Hindi", null, null)
    private val saiyaara = SavedItem("saavn:a1", SavedKind.Album, "Saiyaara", "Various Artists", null)
    private val arijit = SavedItem("saavn:ar1", SavedKind.Artist, "Arijit Singh", null, null)
    private val saaya = SavedItem("saavn:s1", SavedKind.Show, "Saaya: A Cursed Love Story", null, null)
    private val saved = listOf(romance, saiyaara, arijit, saaya)

    private fun titles(entries: List<LibraryEntry>) = entries.map { it.title }

    @Test
    fun `no filter lists own playlists first, then saved items in their order`() {
        assertEquals(
            listOf("Road Trip", "Best Of Romance - Hindi", "Saiyaara", "Arijit Singh", "Saaya: A Cursed Love Story"),
            titles(libraryEntries(listOf(roadTrip), saved, filter = null, query = "")),
        )
    }

    @Test
    fun `each filter keeps only its kind, and Playlists covers own and saved playlists`() {
        assertEquals(listOf("Road Trip", "Best Of Romance - Hindi"), titles(libraryEntries(listOf(roadTrip), saved, LibraryFilter.Playlists, "")))
        assertEquals(listOf("Saiyaara"), titles(libraryEntries(listOf(roadTrip), saved, LibraryFilter.Albums, "")))
        assertEquals(listOf("Arijit Singh"), titles(libraryEntries(listOf(roadTrip), saved, LibraryFilter.Artists, "")))
        assertEquals(listOf("Saaya: A Cursed Love Story"), titles(libraryEntries(listOf(roadTrip), saved, LibraryFilter.Podcasts, "")))
    }

    @Test
    fun `search matches titles case-insensitively, ignoring surrounding spaces, within the filter`() {
        assertEquals(listOf("Road Trip"), titles(libraryEntries(listOf(roadTrip), saved, null, "  road ")))
        assertEquals(listOf("Saiyaara", "Saaya: A Cursed Love Story"), titles(libraryEntries(listOf(roadTrip), saved, null, "SA")))
        assertEquals(emptyList<String>(), titles(libraryEntries(listOf(roadTrip), saved, LibraryFilter.Albums, "road")))
    }

    @Test
    fun `built-in rows show only without a filter, Recently Played only once something was played`() {
        assertEquals(BuiltInRow.entries, builtInRows(null, "", hasRecentlyPlayed = true))
        assertEquals(listOf(BuiltInRow.LikedSongs, BuiltInRow.NewPlaylist), builtInRows(null, "", hasRecentlyPlayed = false))
        assertEquals(emptyList<BuiltInRow>(), builtInRows(LibraryFilter.Albums, "", hasRecentlyPlayed = true))
    }

    @Test
    fun `while searching, built-in rows are matched by title and New Playlist hides`() {
        assertEquals(listOf(BuiltInRow.LikedSongs), builtInRows(null, "liked", hasRecentlyPlayed = true))
        assertEquals(listOf(BuiltInRow.RecentlyPlayed), builtInRows(null, "recent", hasRecentlyPlayed = true))
        assertEquals(emptyList<BuiltInRow>(), builtInRows(null, "recent", hasRecentlyPlayed = false))
        assertEquals(emptyList<BuiltInRow>(), builtInRows(null, "new", hasRecentlyPlayed = true))
    }

    @Test
    fun `saved items read as in the design`() {
        assertEquals("Album · Various Artists", saiyaara.subtitleText())
        assertEquals("Album", saiyaara.copy(subtitle = " ").subtitleText())
        assertEquals("Playlist · JioSaavn", romance.subtitleText())
        assertEquals("Artist", arijit.subtitleText())
        assertEquals("Podcast", saaya.subtitleText())
        assertEquals("Playlist · 18 songs", playlistSubtitle(18))
        assertEquals("Playlist · 1 song", playlistSubtitle(1))
        assertEquals("Playlist · 0 songs", playlistSubtitle(0))
    }

    @Test
    fun `total length reads as minutes, or hours and minutes`() {
        assertNull(totalLengthText(0))
        assertEquals("1 min", totalLengthText(20))
        assertEquals("34 min", totalLengthText(34 * 60 + 10))
        assertEquals("1 hr", totalLengthText(3600))
        assertEquals("4 hr 10 min", totalLengthText(4 * 3600 + 10 * 60))
    }

    @Test
    fun `page subtitle joins kind, song count and length`() {
        val song = Track("saavn:1", "Saiyaara", "Tanishk Bagchi", null, null, durationSec = 255, imageUrl = null)
        assertEquals("Playlist · 8 songs · 34 min", pageSubtitle("Playlist", List(8) { song }))
        assertEquals("0 songs", pageSubtitle(null, emptyList()))
    }

    @Test
    fun `add to playlist messages`() {
        assertEquals("Added To Road Trip", addedMessage("Road Trip", 1))
        assertEquals("This song is already in your playlist.", addedMessage("Road Trip", 0))
    }
}
