package com.naad.music.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.media3.common.Player
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Where playback stopped: the queue, the current song in it, and how far into that song. [autoplay] holds the indices
 * of songs autoplay added, so they are still marked as such (and don't seed the next station) after a restart.
 * [title] is what the queue is playing from ("Playing from"), and [stations] the Home radio station each song came
 * from (by index), so a station keeps going after a restart.
 */
data class QueueSnapshot(
    val tracks: List<Track>,
    val index: Int,
    val positionMs: Long,
    val autoplay: Set<Int> = emptySet(),
    val title: String? = null,
    val stations: Map<Int, String> = emptyMap(),
    val shuffle: Boolean = false,
    /** Media3's `Player.REPEAT_MODE_*`. */
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
) {
    /** The same snapshot with the index, position and autoplay indices forced into range; null when there is nothing to resume. */
    fun forResume(): QueueSnapshot? {
        if (tracks.isEmpty()) return null
        return copy(
            index = index.coerceIn(0, tracks.lastIndex),
            positionMs = positionMs.coerceAtLeast(0),
            autoplay = autoplay.filterTo(HashSet()) { it in tracks.indices },
            stations = stations.filterKeys { it in tracks.indices },
        )
    }

    companion object {
        val Empty = QueueSnapshot(emptyList(), 0, 0)
    }
}

/** The persisted shape, kept apart from [QueueSnapshot] like [StoredTrack] is kept apart from [Track]. */
@Serializable
internal data class SavedQueue(
    val tracks: List<StoredTrack> = emptyList(),
    val index: Int = 0,
    val positionMs: Long = 0,
    /** Added with autoplay: files written before it load with none. */
    val autoplay: List<Int> = emptyList(),
    /** Added in v2.0, like [stations]: older files load without them. */
    val title: String? = null,
    val stations: Map<Int, String> = emptyMap(),
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
) {
    fun toSnapshot() =
        QueueSnapshot(tracks.map(StoredTrack::toTrack), index, positionMs, autoplay.toSet(), title, stations, shuffle, repeatMode)

    companion object {
        fun from(snapshot: QueueSnapshot) = SavedQueue(
            snapshot.tracks.map(StoredTrack::from),
            snapshot.index,
            snapshot.positionMs,
            snapshot.autoplay.sorted(),
            snapshot.title,
            snapshot.stations,
            snapshot.shuffle,
            snapshot.repeatMode,
        )
    }
}

internal object SavedQueueSerializer : Serializer<SavedQueue> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = SavedQueue()

    override suspend fun readFrom(input: InputStream): SavedQueue = try {
        json.decodeFromString(SavedQueue.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unable to read the saved queue", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Unable to read the saved queue", e)
    }

    override suspend fun writeTo(t: SavedQueue, output: OutputStream) {
        output.write(json.encodeToString(SavedQueue.serializer(), t).encodeToByteArray())
    }
}

/**
 * The queue and playing position, so the app can come back to where it was after the process was killed. Only
 * track snapshots are kept (never stream URLs), and the file is replaced as a whole each time.
 */
class QueueStateStore internal constructor(
    private val dataStore: DataStore<SavedQueue>,
    scope: CoroutineScope,
) {
    private val latest = MutableStateFlow<QueueSnapshot?>(null)

    init {
        // Writes happen in the background and only the newest snapshot matters: if another arrives while one is
        // being written, the older one is dropped. An identical snapshot doesn't count as a new one.
        scope.launch {
            latest.filterNotNull().collectLatest { write(it) }
        }
    }

    /** Fire and forget; safe to call as often as the player's events come. */
    fun save(snapshot: QueueSnapshot) {
        latest.value = snapshot
    }

    internal suspend fun write(snapshot: QueueSnapshot) {
        try {
            dataStore.updateData { SavedQueue.from(snapshot) }
        } catch (_: IOException) {
            // Best effort: not being able to remember the queue must never take the app down.
        }
    }

    /** What was saved last, or [QueueSnapshot.Empty]. */
    suspend fun load(): QueueSnapshot = dataStore.data
        .catch { e -> if (e is IOException) emit(SavedQueue()) else throw e }
        .first()
        .toSnapshot()

    companion object {
        private const val FILE_NAME = "queue_state.json"

        fun create(context: Context, scope: CoroutineScope): QueueStateStore = QueueStateStore(
            DataStoreFactory.create(
                serializer = SavedQueueSerializer,
                // A damaged file means nothing to resume, not a crash on every launch.
                corruptionHandler = ReplaceFileCorruptionHandler { SavedQueue() },
                scope = scope,
                produceFile = { context.dataStoreFile(FILE_NAME) },
            ),
            scope,
        )
    }
}
