package com.naad.music.data

import android.content.Context
import androidx.datastore.dataStoreFile
import com.naad.music.data.library.LikedSongDao
import com.naad.music.data.library.LikedSongEntity
import com.naad.music.model.ArtistRef
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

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

/** v1.2's liked-songs file (DataStore, JSON), newest first. Only read once, to move it into the library database. */
@Serializable
internal data class LikedSongs(val tracks: List<StoredTrack> = emptyList())

private val legacyJson = Json { ignoreUnknownKeys = true }

/**
 * v1.2's liked songs as library rows, keeping their order: the newest gets [now], each older one a millisecond less.
 * Null if the text isn't a readable liked-songs file.
 */
internal fun legacyLikedSongs(text: String, now: Long): List<LikedSongEntity>? = try {
    legacyJson.decodeFromString(LikedSongs.serializer(), text).tracks
        .distinctBy { it.id }
        .mapIndexed { i, track -> LikedSongEntity(track.id, track, now - i) }
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    null
}

/**
 * The songs the user liked, in the library database (Phase 6.2; v1.2 kept them in a DataStore file). The screens use
 * the same three members as before: [tracks], [likedIds] and [toggle].
 *
 * On first start after the update, v1.2's file is moved in ([migrateLegacyFile]): its songs are added in their order,
 * then the file is renamed to `liked_songs.json.migrated` (kept as a backup, never deleted). A file that can't be read
 * is left where it is, untouched.
 */
class LikedSongsStore internal constructor(
    private val dao: LikedSongDao,
    scope: CoroutineScope,
    private val legacyFile: File?,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /** Liked songs, most recently liked first. */
    val tracks: Flow<List<Track>> = dao.all().map { rows -> rows.map { it.track.toTrack() } }

    /** For heart buttons. Empty until the database has been read (a few milliseconds after start). */
    val likedIds: StateFlow<Set<String>> = dao.ids()
        .map { it.toHashSet() as Set<String> }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    init {
        scope.launch { migrateLegacyFile() }
    }

    /** Likes the track if it isn't liked yet, otherwise unlikes it. */
    suspend fun toggle(track: Track) {
        if (dao.isLiked(track.id)) dao.delete(track.id)
        else dao.insert(listOf(LikedSongEntity(track.id, StoredTrack.from(track), clock())))
    }

    internal suspend fun migrateLegacyFile() {
        val file = legacyFile?.takeIf { it.isFile } ?: return
        val text = try {
            file.readText()
        } catch (_: IOException) {
            return
        }
        val rows = legacyLikedSongs(text, clock()) ?: return
        // INSERT OR IGNORE: a song liked again in the new version before this ran keeps its new time.
        dao.insert(rows)
        file.renameTo(File(file.parentFile, file.name + ".migrated"))
    }

    companion object {
        private const val LEGACY_FILE_NAME = "liked_songs.json"

        internal fun create(context: Context, dao: LikedSongDao, scope: CoroutineScope): LikedSongsStore =
            LikedSongsStore(dao, scope, context.dataStoreFile(LEGACY_FILE_NAME))
    }
}
