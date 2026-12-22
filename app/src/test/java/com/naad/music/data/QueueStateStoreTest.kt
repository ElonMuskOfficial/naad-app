package com.naad.music.data

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.media3.common.Player
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class QueueStateStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun track(n: Int) = Track(
        id = "saavn:$n",
        title = "Song $n",
        artists = "Artist $n",
        album = "Album",
        albumId = "saavn:a",
        durationSec = 200 + n,
        imageUrl = "https://c.saavncdn.com/x-500x500.webp",
    )

    /** A store over [file] with its own scope; cancel the scope to simulate the process ending. */
    private class Instance(file: File) {
        val job = Job()
        val scope = CoroutineScope(Dispatchers.IO + job)
        val store = QueueStateStore(
            DataStoreFactory.create(
                serializer = SavedQueueSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { SavedQueue() },
                scope = scope,
                produceFile = { file },
            ),
            scope,
        )

        suspend fun close() = job.cancelAndJoin()
    }

    @Test
    fun `starts with nothing to resume`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            assertEquals(QueueSnapshot.Empty, db.store.load())
            assertNull(db.store.load().forResume())
        } finally {
            db.close()
        }
    }

    @Test
    fun `a saved queue comes back after a restart`() = runBlocking {
        val file = folder.newFile()
        val snapshot = QueueSnapshot(listOf(track(1), track(2), track(3)), index = 1, positionMs = 42_000)

        val first = Instance(file)
        first.store.write(snapshot)
        first.close()

        val second = Instance(file)
        try {
            assertEquals(snapshot, second.store.load())
        } finally {
            second.close()
        }
    }

    @Test
    fun `save writes in the background and the newest snapshot wins`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            db.store.save(QueueSnapshot(listOf(track(1)), 0, 1_000))
            db.store.save(QueueSnapshot(listOf(track(1), track(2)), 1, 2_000))
            val expected = QueueSnapshot(listOf(track(1), track(2)), 1, 2_000)

            // The write is asynchronous: give it a moment instead of reading straight away.
            var loaded = db.store.load()
            var tries = 0
            while (loaded != expected && tries++ < 100) {
                delay(20)
                loaded = db.store.load()
            }
            assertEquals(expected, loaded)
        } finally {
            db.close()
        }
    }

    @Test
    fun `an emptied queue is saved as nothing to resume`() = runBlocking {
        val db = Instance(folder.newFile())
        try {
            db.store.write(QueueSnapshot(listOf(track(1)), 0, 5_000))
            db.store.write(QueueSnapshot.Empty)
            assertNull(db.store.load().forResume())
        } finally {
            db.close()
        }
    }

    @Test
    fun `songs autoplay added stay marked after a restart`() = runBlocking {
        val file = folder.newFile()
        val first = Instance(file)
        first.store.write(QueueSnapshot(listOf(track(1), track(2), track(3)), index = 0, positionMs = 0, autoplay = setOf(1, 2)))
        first.close()

        val second = Instance(file)
        try {
            assertEquals(setOf(1, 2), second.store.load().autoplay)
        } finally {
            second.close()
        }
    }

    @Test
    fun `the source and the songs' stations come back after a restart`() = runBlocking {
        val file = folder.newFile()
        val first = Instance(file)
        first.store.write(
            QueueSnapshot(listOf(track(1), track(2)), index = 0, positionMs = 0, title = "Romance", stations = mapOf(1 to "st_1")),
        )
        first.close()

        val second = Instance(file)
        try {
            val loaded = second.store.load()
            assertEquals("Romance", loaded.title)
            assertEquals(mapOf(1 to "st_1"), loaded.stations)
        } finally {
            second.close()
        }
    }

    @Test
    fun `a file saved before v2 loads without a source or stations`() {
        val old = """{"tracks":[],"index":0,"positionMs":0,"autoplay":[]}"""
        val saved = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(SavedQueue.serializer(), old)
        assertEquals(null, saved.title)
        assertEquals(emptyMap<Int, String>(), saved.stations)
        assertEquals(false, saved.shuffle)
        assertEquals(Player.REPEAT_MODE_OFF, saved.repeatMode)
    }

    @Test
    fun `shuffle and repeat come back after a restart`() = runBlocking {
        val file = folder.newFile()
        val snapshot = QueueSnapshot(listOf(track(1)), 0, 0, shuffle = true, repeatMode = Player.REPEAT_MODE_ALL)
        val first = Instance(file)
        first.store.write(snapshot)
        first.close()

        val second = Instance(file)
        try {
            assertEquals(snapshot, second.store.load())
        } finally {
            second.close()
        }
    }

    @Test
    fun `station indices outside the queue are dropped on resume`() {
        val snapshot = QueueSnapshot(listOf(track(1)), index = 0, positionMs = 0, stations = mapOf(0 to "a", 3 to "b"))
        assertEquals(mapOf(0 to "a"), snapshot.forResume()?.stations)
    }

    @Test
    fun `autoplay indices outside the queue are dropped on resume`() {
        val snapshot = QueueSnapshot(listOf(track(1), track(2)), index = 0, positionMs = 0, autoplay = setOf(1, 5, -1))
        assertEquals(setOf(1), snapshot.forResume()?.autoplay)
    }

    @Test
    fun `forResume puts the index and position back in range`() {
        val tracks = listOf(track(1), track(2))
        assertEquals(1, QueueSnapshot(tracks, index = 9, positionMs = 0).forResume()?.index)
        assertEquals(0, QueueSnapshot(tracks, index = -3, positionMs = 0).forResume()?.index)
        assertEquals(0L, QueueSnapshot(tracks, index = 0, positionMs = -5).forResume()?.positionMs)
        assertEquals(1_234L, QueueSnapshot(tracks, index = 0, positionMs = 1_234).forResume()?.positionMs)
    }

    @Test
    fun `a damaged file means nothing to resume, not a crash`() = runBlocking {
        val file = folder.newFile().apply { writeText("{ this is not json") }
        val db = Instance(file)
        try {
            assertTrue(db.store.load().tracks.isEmpty())
        } finally {
            db.close()
        }
    }
}
