package com.naad.music.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * The persisted shape of a liked song: a snapshot of what the lists need (id, title, artists, album,
 * duration, artwork URL) so the Liked screen opens without the network. It is deliberately separate
 * from [Track] so renaming a model field can't break data already on a device. Stream URLs and signed
 * links are never stored.
 */
@Serializable
internal data class StoredTrack(
    val id: String,
    val title: String,
    val artists: String = "",
    val album: String? = null,
    val albumId: String? = null,
    val durationSec: Int = 0,
    val imageUrl: String? = null,
    /** Added later: files written before it load with none, and those songs show their artists as plain text. */
    val artistRefs: List<StoredArtistRef> = emptyList(),
    /** Added with the song details (Phase 5): older files load without them. */
    val explicit: Boolean = false,
    val playCount: Long? = null,
    val label: String? = null,
    val releaseDate: String? = null,
    val composer: String? = null,
    val hasLyrics: Boolean? = null,
) {
    fun toTrack() = Track(
        id, title, artists, album, albumId, durationSec, imageUrl, artistRefs.map { ArtistRef(it.id, it.name) },
        explicit = explicit, playCount = playCount, label = label, releaseDate = releaseDate, composer = composer,
        hasLyrics = hasLyrics,
    )

    companion object {
        fun from(track: Track) = StoredTrack(
            id = track.id,
            title = track.title,
            artists = track.artists,
            album = track.album,
            albumId = track.albumId,
            durationSec = track.durationSec,
            imageUrl = track.imageUrl,
            artistRefs = track.artistRefs.map { StoredArtistRef(it.id, it.name) },
            explicit = track.explicit,
            playCount = track.playCount,
            label = track.label,
            releaseDate = track.releaseDate,
            composer = track.composer,
            hasLyrics = track.hasLyrics,
        )
    }
}

/** The persisted shape of an [ArtistRef]. */
@Serializable
internal data class StoredArtistRef(val id: String, val name: String)

/** Newest first. */
@Serializable
internal data class LikedSongs(val tracks: List<StoredTrack> = emptyList())

internal object LikedSongsSerializer : Serializer<LikedSongs> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = LikedSongs()

    override suspend fun readFrom(input: InputStream): LikedSongs = try {
        json.decodeFromString(LikedSongs.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unable to read liked songs", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("Unable to read liked songs", e)
    }

    override suspend fun writeTo(t: LikedSongs, output: OutputStream) {
        output.write(json.encodeToString(LikedSongs.serializer(), t).encodeToByteArray())
    }
}

/** The songs the user liked. (The other thing Naad persists is the playback queue, in [QueueStateStore].) */
class LikedSongsStore internal constructor(
    private val dataStore: DataStore<LikedSongs>,
    scope: CoroutineScope,
) {
    private val data: Flow<LikedSongs> = dataStore.data.catch { e ->
        if (e is IOException) emit(LikedSongs()) else throw e
    }

    /** Liked songs, most recently liked first. */
    val tracks: Flow<List<Track>> = data.map { liked -> liked.tracks.map(StoredTrack::toTrack) }

    /** For heart buttons. Empty until the file has been read (a few milliseconds after start). */
    val likedIds: StateFlow<Set<String>> = data
        .map { liked -> liked.tracks.mapTo(HashSet()) { it.id } as Set<String> }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Likes the track if it isn't liked yet, otherwise unlikes it. */
    suspend fun toggle(track: Track) {
        dataStore.updateData { current ->
            if (current.tracks.any { it.id == track.id }) {
                LikedSongs(current.tracks.filterNot { it.id == track.id })
            } else {
                LikedSongs(listOf(StoredTrack.from(track)) + current.tracks)
            }
        }
    }

    companion object {
        private const val FILE_NAME = "liked_songs.json"

        fun create(context: Context, scope: CoroutineScope): LikedSongsStore = LikedSongsStore(
            DataStoreFactory.create(
                serializer = LikedSongsSerializer,
                // A damaged file starts an empty list instead of crashing every launch.
                corruptionHandler = ReplaceFileCorruptionHandler { LikedSongs() },
                scope = scope,
                produceFile = { context.dataStoreFile(FILE_NAME) },
            ),
            scope,
        )
    }
}
