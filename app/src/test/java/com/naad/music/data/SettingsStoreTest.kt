package com.naad.music.data

import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    /** A store over [file] with its own scope; [close] simulates the process ending. */
    private class Instance(file: File) {
        val job = Job()
        val scope = CoroutineScope(Dispatchers.IO + job)
        val store = SettingsStore(
            DataStoreFactory.create(
                serializer = SavedSettingsSerializer,
                corruptionHandler = ReplaceFileCorruptionHandler { SavedSettings() },
                scope = scope,
                produceFile = { file },
            ),
            scope,
        )

        suspend fun close() = job.cancelAndJoin()
    }

    private fun file() = File(folder.root, "settings.json")

    @Test
    fun `explicit content is not skipped by default`() = runBlocking {
        val db = Instance(file())
        try {
            assertFalse(db.store.skipExplicit.value)
        } finally {
            db.close()
        }
    }

    @Test
    fun `turning explicit content on is saved and read back after a restart`() = runBlocking {
        val first = Instance(file())
        first.store.setSkipExplicit(true)
        withTimeout(5_000) { first.store.skipExplicit.first { it } }
        first.close()

        val second = Instance(file())
        try {
            assertTrue(withTimeout(5_000) { second.store.skipExplicit.first { it } })
            // The other settings keep their defaults.
            assertTrue(second.store.autoplay.value)
            assertEquals(AudioQuality(), second.store.quality.value)
        } finally {
            second.close()
        }
    }

    @Test
    fun `a settings file from before the explicit switch reads as not skipping`() = runBlocking {
        file().writeText("""{"autoplay":false,"wifiKbps":160,"mobileKbps":48}""")
        val db = Instance(file())
        try {
            assertEquals(AudioQuality(160, 48), withTimeout(5_000) { db.store.quality.first { it.wifiKbps == 160 } })
            assertFalse(db.store.autoplay.value)
            assertFalse(db.store.skipExplicit.value)
        } finally {
            db.close()
        }
    }
}
