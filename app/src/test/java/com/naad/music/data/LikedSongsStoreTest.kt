package com.naad.music.data

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import app.cash.turbine.test
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LikedSongsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun track(n: Int) = Track(
        id = "saavn:$n",
        title = "Song $n",
        artists = "Artist $n",
        album = "Album",
        albumId = "saavn:a",
        durationSec = 200 + n,
        imageUrl = "https://c.saavncdn.com/x-150x150.webp",
    )

    /** A store over [file] with its own scope; cancel the scope to simulate the process ending. */
    private class Instance(file: File) {
        val job = Job()
        val scope = CoroutineScope(Dispatchers.IO + job)
        val store = LikedSongsStore(
            DataStoreFactory.create(
                serializer = LikedSongsSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { LikedSongs() },
                scope = scope,
                produceFile = { file },
            ),
            scope,
        )

        suspend fun close() = job.cancelAndJoin()
    }

    @Test
    fun `starts empty`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            assertEquals(emptyList<Track>(), db.store.tracks.first())
            assertEquals(emptySet<String>(), db.store.likedIds.value)
        } finally {
            db.close()
        }
    }

    @Test
    fun `toggle likes newest first and a second toggle unlikes`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            db.store.toggle(track(1))
            db.store.toggle(track(2))
            assertEquals(listOf(track(2), track(1)), db.store.tracks.first())

            db.store.toggle(track(2))
            assertEquals(listOf(track(1)), db.store.tracks.first())

            db.store.toggle(track(1))
            assertEquals(emptyList<Track>(), db.store.tracks.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun `likedIds follows the list`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            db.store.likedIds.test {
                assertEquals(emptySet<String>(), awaitItem())
                db.store.toggle(track(1))
                assertEquals(setOf("saavn:1"), awaitItem())
                db.store.toggle(track(2))
                assertEquals(setOf("saavn:1", "saavn:2"), awaitItem())
                db.store.toggle(track(1))
                assertEquals(setOf("saavn:2"), awaitItem())
            }
        } finally {
            db.close()
        }
    }

    @Test
    fun `liked songs survive a restart with every snapshot field`() = runBlocking {
        val file = folder.newFile()
        val first = Instance(file)
        first.store.toggle(track(1))
        first.store.toggle(track(2).copy(album = null, albumId = null, imageUrl = null, durationSec = 0))
        first.close()

        val second = Instance(file)
        try {
            assertEquals(
                listOf(track(2).copy(album = null, albumId = null, imageUrl = null, durationSec = 0), track(1)),
                second.store.tracks.first(),
            )
        } finally {
            second.close()
        }
    }

    @Test
    fun `a corrupt file is replaced with an empty list and still works`() = runBlocking {
        val file = folder.newFile().apply { writeText("{ this is not json") }
        val db = Instance(file)
        try {
            assertEquals(emptyList<Track>(), db.store.tracks.first())
            db.store.toggle(track(1))
            assertEquals(listOf(track(1)), db.store.tracks.first())
        } finally {
            db.close()
        }
    }

    @Test
    fun `unknown fields in the file are ignored`() = runBlocking {
        val file = folder.newFile().apply {
            writeText("""{"tracks":[{"id":"saavn:9","title":"T","futureField":"x"}],"alsoNew":1}""")
        }
        val db = Instance(file)
        try {
            val loaded = db.store.tracks.first().single()
            assertEquals("saavn:9", loaded.id)
            assertEquals("", loaded.artists)
            assertEquals(0, loaded.durationSec)
        } finally {
            db.close()
        }
    }

    @Test
    fun `the file holds only the snapshot fields, no stream urls`() = runBlocking {
        val file = folder.newFile()
        val db = Instance(file)
        db.store.toggle(track(1))
        db.close()

        val text = file.readText()
        assertTrue(text.contains("\"id\":\"saavn:1\""))
        assertTrue(listOf("encrypted", "stream", "_320", ".mp4").none { it in text })
    }

    @Test
    fun `artist ids survive a restart`() = runBlocking {
        val file = folder.newFile()
        val withArtists = track(1).copy(artistRefs = listOf(ArtistRef("saavn:a", "A"), ArtistRef("saavn:b", "B")))
        val first = Instance(file)
        first.store.toggle(withArtists)
        first.close()

        val second = Instance(file)
        try {
            assertEquals(listOf(withArtists), second.store.tracks.first())
        } finally {
            second.close()
        }
    }

    @Test
    fun `songs saved before artist ids were kept still load, without links`() = runBlocking {
        val file = folder.newFile().apply {
            writeText("""{"tracks":[{"id":"saavn:9","title":"T","artists":"A, B","albumId":"saavn:7"}]}""")
        }
        val db = Instance(file)
        try {
            val loaded = db.store.tracks.first().single()
            assertEquals("A, B", loaded.artists)
            assertEquals("saavn:7", loaded.albumId)
            assertEquals(emptyList<ArtistRef>(), loaded.artistRefs)
        } finally {
            db.close()
        }
    }
}
