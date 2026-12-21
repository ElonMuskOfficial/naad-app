package com.naad.music.data

import com.naad.music.data.library.PlaylistNameError
import com.naad.music.data.library.PlaylistNameException
import com.naad.music.data.library.checkPlaylistName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Moving v1.2's liked-songs file into the library database (Phase 6.2). The database side (toggle, order, the move
 * itself) is tested on a real database in `LibraryDatabaseTest` (androidTest).
 */
class LikedSongsStoreTest {
    @Test
    fun `the file's order is kept, newest first`() {
        val rows = legacyLikedSongs("""{"tracks":[{"id":"saavn:2","title":"B"},{"id":"saavn:1","title":"A"}]}""", now = 1_000)!!
        assertEquals(listOf("saavn:2", "saavn:1"), rows.map { it.trackId })
        assertEquals(listOf(1_000L, 999L), rows.map { it.likedAt })
    }

    @Test
    fun `a song listed twice is moved once`() {
        val rows = legacyLikedSongs("""{"tracks":[{"id":"saavn:1","title":"A"},{"id":"saavn:1","title":"A"}]}""", now = 5)!!
        assertEquals(listOf("saavn:1"), rows.map { it.trackId })
    }

    @Test
    fun `unknown fields are ignored and songs saved before artist ids still load`() {
        val rows = legacyLikedSongs(
            """{"tracks":[{"id":"saavn:9","title":"T","artists":"A, B","albumId":"saavn:7","futureField":"x"}],"alsoNew":1}""",
            now = 1,
        )!!
        val track = rows.single().track.toTrack()
        assertEquals("A, B", track.artists)
        assertEquals("saavn:7", track.albumId)
        assertEquals(emptyList<Any>(), track.artistRefs)
    }

    @Test
    fun `a file that isn't a liked-songs file is not read, so it is left untouched`() {
        assertNull(legacyLikedSongs("{ this is not json", now = 1))
    }

    @Test
    fun `an empty file of songs moves nothing`() {
        assertEquals(emptyList<Any>(), legacyLikedSongs("""{"tracks":[]}""", now = 1))
    }

    // --- playlist names (JioSaavn's rules and messages) ---

    @Test
    fun `playlist names are trimmed`() {
        assertEquals("Road Trip", checkPlaylistName("  Road Trip ").getOrThrow())
    }

    @Test
    fun `a blank playlist name is refused`() {
        val error = (checkPlaylistName("   ").exceptionOrNull() as PlaylistNameException).error
        assertEquals(PlaylistNameError.Blank, error)
    }

    @Test
    fun `a playlist can't be named Liked Songs, in any case`() {
        val error = (checkPlaylistName("liked songs").exceptionOrNull() as PlaylistNameException).error
        assertEquals(PlaylistNameError.LikedSongs, error)
    }

    @Test
    fun `a name another playlist has is refused, in any case`() {
        val error = (checkPlaylistName(" road trip ", listOf("Road Trip", "Gym")).exceptionOrNull() as PlaylistNameException).error
        assertEquals(PlaylistNameError.Duplicate, error)
        assertEquals("Party", checkPlaylistName("Party", listOf("Road Trip", "Gym")).getOrThrow())
    }
}
