package com.naad.music.data.library

import com.naad.music.data.StoredTrack
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One of the user's own playlists, as My Library lists it. [covers] are the first songs' artwork (the 2x2 mosaic). */
data class UserPlaylist(val id: Long, val name: String, val songCount: Int, val covers: List<String>)

/** Something saved from JioSaavn (an album or playlist) or followed (an artist or a show). */
data class SavedItem(val id: String, val kind: SavedKind, val title: String, val subtitle: String?, val imageUrl: String?)

/** Why a playlist name was refused; the messages are JioSaavn's own. */
enum class PlaylistNameError(val message: String) {
    Blank("Playlist name cannot be empty or have only blank spaces!"),
    LikedSongs("Playlist cannot be named \"Liked Songs\""),
    Duplicate("Playlist by the same name already exists."),
}

/**
 * Checks a new playlist name against the rules and the user's [otherNames] (their other playlists; letter case doesn't
 * make a name different); returns the trimmed name, or why it is refused.
 */
fun checkPlaylistName(name: String, otherNames: Collection<String> = emptyList()): Result<String> {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> Result.failure(PlaylistNameException(PlaylistNameError.Blank))
        trimmed.equals(LIKED_SONGS, ignoreCase = true) -> Result.failure(PlaylistNameException(PlaylistNameError.LikedSongs))
        otherNames.any { it.trim().equals(trimmed, ignoreCase = true) } -> Result.failure(PlaylistNameException(PlaylistNameError.Duplicate))
        else -> Result.success(trimmed)
    }
}

class PlaylistNameException(val error: PlaylistNameError) : IllegalArgumentException(error.message)

private const val LIKED_SONGS = "Liked Songs"

/** No playlist has this id (Room's ids start at 1): "every playlist" for [UserPlaylistDao.namesExcept]. */
private const val NO_PLAYLIST = 0L

/** Songs kept in Recently Played; older plays drop off. */
internal const val RECENTLY_PLAYED_LIMIT = 200

/** Searches kept in Recent Searches. */
internal const val RECENT_SEARCH_LIMIT = 20

/**
 * Everything the user keeps besides liked songs (those are [com.naad.music.data.LikedSongsStore]): Recently Played,
 * Recent Searches, their own playlists, and what they saved or followed. All on the phone, in [LibraryDatabase].
 */
class Library internal constructor(
    private val db: LibraryDatabase,
    scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    // --- Recently Played ---

    /** Newest first. */
    val recentlyPlayed: Flow<List<Track>> = db.recentlyPlayed().latest(RECENTLY_PLAYED_LIMIT).map { rows -> rows.map { it.track.toTrack() } }

    /** Called when a song starts playing; a song played again moves to the top. */
    suspend fun recordPlayed(track: Track) {
        db.recentlyPlayed().record(RecentlyPlayedEntity(track.id, StoredTrack.from(track), clock()), RECENTLY_PLAYED_LIMIT)
    }

    suspend fun clearRecentlyPlayed() = db.recentlyPlayed().clear()

    // --- Recent Searches ---

    /** Newest first. */
    val recentSearches: Flow<List<String>> = db.recentSearches().all()

    /** A search the user ran; blank ones are ignored, and running one again moves it to the top. */
    suspend fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        db.recentSearches().record(RecentSearchEntity(trimmed, clock()), RECENT_SEARCH_LIMIT)
    }

    suspend fun removeSearch(query: String) = db.recentSearches().delete(query)

    suspend fun clearRecentSearches() = db.recentSearches().clear()

    // --- The user's playlists ---

    /** Most recently changed first. */
    val playlists: Flow<List<UserPlaylist>> = combine(db.playlists().all(), db.playlists().firstSongs()) { lists, firsts ->
        val covers = firsts.groupBy { it.playlistId }
        lists.map { p ->
            val songs = covers[p.id].orEmpty()
            UserPlaylist(p.id, p.name, songCount = 0, covers = songs.mapNotNull { it.track.imageUrl })
        }
    }.combine(db.playlists().counts()) { lists, counts ->
        val byId = counts.associate { it.playlistId to it.songCount }
        lists.map { it.copy(songCount = byId[it.id] ?: 0) }
    }

    fun playlistSongs(playlistId: Long): Flow<List<Track>> = db.playlists().songs(playlistId).map { rows -> rows.map { it.track.toTrack() } }

    /**
     * Creates a playlist; fails with a [PlaylistNameException] for a blank name, "Liked Songs" or the name of another of
     * the user's playlists. Returns its id.
     */
    suspend fun createPlaylist(name: String): Result<Long> = checkPlaylistName(name, db.playlists().namesExcept(NO_PLAYLIST)).map { valid ->
        val now = clock()
        db.playlists().insertPlaylist(UserPlaylistEntity(name = valid, createdAt = now, updatedAt = now))
    }

    /** Renames a playlist, by the same rules as [createPlaylist] (keeping its own name is fine). */
    suspend fun renamePlaylist(id: Long, name: String): Result<Unit> = checkPlaylistName(name, db.playlists().namesExcept(id)).map { valid ->
        db.playlists().rename(id, valid, clock())
    }

    suspend fun deletePlaylist(id: Long) = db.playlists().delete(id)

    /** Adds the songs not in the playlist yet, at its end; returns how many were added (0: all already there). */
    suspend fun addToPlaylist(playlistId: Long, tracks: List<Track>): Int =
        db.playlists().addSongs(playlistId, tracks.map(StoredTrack::from), clock())

    suspend fun removeFromPlaylist(playlistId: Long, trackId: String) = db.playlists().removeSong(playlistId, trackId, clock())

    // --- Saved and followed ---

    /** Newest first. */
    val saved: Flow<List<SavedItem>> = db.savedItems().all().map { rows ->
        rows.map { SavedItem(it.id, it.kind, it.title, it.subtitle, it.imageUrl) }
    }

    /** For Save / Follow buttons. Empty until the database has been read. */
    val savedIds: StateFlow<Set<String>> = db.savedItems().ids()
        .map { it.toHashSet() as Set<String> }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    /** Saves (or follows) [item] if it isn't yet, otherwise removes it. */
    suspend fun toggleSaved(item: SavedItem) {
        if (item.id in savedIds.value) db.savedItems().delete(item.id)
        else db.savedItems().upsert(SavedItemEntity(item.id, item.kind, item.title, item.subtitle, item.imageUrl, clock()))
    }
}
