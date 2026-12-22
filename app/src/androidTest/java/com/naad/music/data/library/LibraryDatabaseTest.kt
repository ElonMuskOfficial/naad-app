package com.naad.music.data.library

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.naad.music.data.LikedSongsStore
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The library database on a real (in-memory) SQLite: liked songs and their move from v1.2, history, playlists, saved. */
@RunWith(AndroidJUnit4::class)
class LibraryDatabaseTest {
    private lateinit var db: LibraryDatabase
    private lateinit var scope: CoroutineScope
    private lateinit var dir: File
    private var now = 1_000L

    private fun track(n: Int) = Track("saavn:$n", "Song $n", "Artist $n", "Album", "saavn:a", 200 + n, "https://c.saavncdn.com/x-150x150.jpg")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder<LibraryDatabase>(context).setDriver(AndroidSQLiteDriver()).build()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dir = File(context.cacheDir, "library-test-${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        scope.cancel()
        db.close()
        dir.deleteRecursively()
    }

    private fun store(legacy: File? = null) = LikedSongsStore(db.likedSongs(), scope, legacy, clock = { now++ })
    private fun library() = Library(db, scope, clock = { now++ })

    @Test
    fun likesAreNewestFirstAndASecondToggleUnlikes() = runBlocking {
        val liked = store()
        liked.toggle(track(1))
        liked.toggle(track(2))
        assertEquals(listOf(track(2), track(1)), liked.tracks.first())
        liked.toggle(track(2))
        assertEquals(listOf(track(1)), liked.tracks.first())
    }

    @Test
    fun everySnapshotFieldSurvives() = runBlocking {
        val full = track(1).copy(
            artistRefs = listOf(ArtistRef("saavn:x", "X")), explicit = true, playCount = 42, label = "L",
            releaseDate = "2025-07-04", composer = "C", hasLyrics = true,
        )
        store().toggle(full)
        assertEquals(listOf(full), store().tracks.first())
    }

    @Test
    fun v12LikedSongsMoveInOnceInTheirOrderAndTheFileIsKeptAsABackup() = runBlocking {
        val file = File(dir, "liked_songs.json").apply {
            writeText("""{"tracks":[{"id":"saavn:2","title":"Song 2"},{"id":"saavn:1","title":"Song 1"}]}""")
        }
        val liked = store(file)
        liked.migrateLegacyFile()
        assertEquals(listOf("saavn:2", "saavn:1"), liked.tracks.first().map { it.id })
        assertFalse(file.exists())
        assertTrue(File(dir, "liked_songs.json.migrated").exists())
        // Running again (next start) does nothing: the file is gone.
        liked.migrateLegacyFile()
        assertEquals(2, liked.tracks.first().size)
    }

    @Test
    fun anUnreadableV12FileIsLeftUntouched() = runBlocking {
        val file = File(dir, "liked_songs.json").apply { writeText("{ not json") }
        val liked = store(file)
        liked.migrateLegacyFile()
        assertTrue(file.exists())
        assertEquals("{ not json", file.readText())
        assertEquals(emptyList<Track>(), liked.tracks.first())
    }

    @Test
    fun recentlyPlayedMovesARepeatToTheTopAndKeepsTheLimit() = runBlocking {
        val lib = library()
        lib.recordPlayed(track(1))
        lib.recordPlayed(track(2))
        lib.recordPlayed(track(1))
        assertEquals(listOf("saavn:1", "saavn:2"), lib.recentlyPlayed.first().map { it.id })
        repeat(RECENTLY_PLAYED_LIMIT + 5) { lib.recordPlayed(track(100 + it)) }
        assertEquals(RECENTLY_PLAYED_LIMIT, lib.recentlyPlayed.first().size)
    }

    @Test
    fun recentSearchesIgnoreBlanksTrimAndKeepTheLimit() = runBlocking {
        val lib = library()
        lib.recordSearch("  arijit ")
        lib.recordSearch("   ")
        lib.recordSearch("saiyaara")
        lib.recordSearch("arijit")
        assertEquals(listOf("arijit", "saiyaara"), lib.recentSearches.first())
        lib.removeSearch("arijit")
        assertEquals(listOf("saiyaara"), lib.recentSearches.first())
        repeat(RECENT_SEARCH_LIMIT + 3) { lib.recordSearch("q$it") }
        assertEquals(RECENT_SEARCH_LIMIT, lib.recentSearches.first().size)
    }

    @Test
    fun playlistsSkipDuplicatesKeepOrderAndCloseGaps() = runBlocking {
        val lib = library()
        val id = lib.createPlaylist("Road Trip").getOrThrow()
        assertEquals(3, lib.addToPlaylist(id, listOf(track(1), track(2), track(3))))
        assertEquals(1, lib.addToPlaylist(id, listOf(track(2), track(4))))
        lib.removeFromPlaylist(id, "saavn:2")
        assertEquals(listOf("saavn:1", "saavn:3", "saavn:4"), lib.playlistSongs(id).first().map { it.id })
        assertEquals(1, lib.addToPlaylist(id, listOf(track(5))))
        assertEquals(listOf("saavn:1", "saavn:3", "saavn:4", "saavn:5"), lib.playlistSongs(id).first().map { it.id })
        val summary = lib.playlists.first().single()
        assertEquals("Road Trip", summary.name)
        assertEquals(4, summary.songCount)
        assertEquals(4, summary.covers.size)
        lib.deletePlaylist(id)
        assertEquals(emptyList<UserPlaylist>(), lib.playlists.first())
    }

    @Test
    fun invalidPlaylistNamesAreRefused() = runBlocking {
        val lib = library()
        assertTrue(lib.createPlaylist(" ").isFailure)
        assertTrue(lib.createPlaylist("Liked Songs").isFailure)
        assertEquals(emptyList<UserPlaylist>(), lib.playlists.first())
    }

    @Test
    fun aPlaylistNameIsUsedOnce() = runBlocking {
        val lib = library()
        val trip = lib.createPlaylist("Road Trip").getOrThrow()
        val gym = lib.createPlaylist("Gym").getOrThrow()
        assertTrue(lib.createPlaylist("road trip").isFailure)
        assertTrue(lib.renamePlaylist(gym, "Road Trip").isFailure)
        // Keeping its own name (or changing only the letter case) is fine.
        assertTrue(lib.renamePlaylist(trip, "ROAD TRIP").isSuccess)
        assertEquals(setOf("ROAD TRIP", "Gym"), lib.playlists.first().map { it.name }.toSet())
    }

    @Test
    fun savingTogglesAndListsNewestFirst() = runBlocking {
        val lib = library()
        val album = SavedItem("saavn:al", SavedKind.Album, "Saiyaara", "Album", null)
        val artist = SavedItem("saavn:ar", SavedKind.Artist, "Arijit Singh", "Artist", null)
        lib.toggleSaved(album)
        lib.toggleSaved(artist)
        assertEquals(listOf("saavn:ar", "saavn:al"), lib.saved.first().map { it.id })
        lib.toggleSaved(album)
        assertEquals(listOf("saavn:ar"), lib.saved.first().map { it.id })
    }

    @Test
    fun itemsOfDifferentKindsWithTheSameIdAreSavedApart() = runBlocking {
        val lib = library()
        val artist = SavedItem("saavn:1742694", SavedKind.Artist, "An artist", "Artist", null)
        val album = SavedItem("saavn:1742694", SavedKind.Album, "An album", null, null)
        lib.toggleSaved(artist)
        assertEquals(setOf(SavedKey(artist.id, SavedKind.Artist)), lib.savedKeys.first { it.isNotEmpty() })
        lib.toggleSaved(album)
        assertEquals(listOf(album, artist), lib.saved.first())
        lib.toggleSaved(artist)
        assertEquals(listOf(album), lib.saved.first())
    }

    @Test
    fun togglesAtTheSameTimeEachCount() = runBlocking {
        val liked = store()
        val lib = library()
        val album = SavedItem("saavn:al", SavedKind.Album, "Saiyaara", "Album", null)
        // An even number of toggles ends where it started.
        List(20) { scope.async { liked.toggle(track(1)) } }.awaitAll()
        List(20) { scope.async { lib.toggleSaved(album) } }.awaitAll()
        assertEquals(emptyList<Track>(), liked.tracks.first())
        assertEquals(emptyList<SavedItem>(), lib.saved.first())
    }
}
