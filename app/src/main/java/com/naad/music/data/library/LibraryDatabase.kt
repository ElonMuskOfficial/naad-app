package com.naad.music.data.library

import android.content.Context
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.ColumnTypeConverter
import androidx.room3.ColumnTypeConverters
import androidx.room3.Upsert
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import com.naad.music.data.StoredTrack
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json

/*
 * The library (My Library, Phase 6.2): everything the user keeps, on the phone only (no account, no server).
 * Songs are stored as a [StoredTrack] snapshot (JSON), the same shape liked songs had in v1.2, so lists open without the
 * network and a renamed model field can't break data already on a device. Stream URLs and signed links are never stored.
 */

/** A liked song. Newest first by [likedAt]. */
@Entity(tableName = "liked_song")
internal data class LikedSongEntity(
    @PrimaryKey val trackId: String,
    val track: StoredTrack,
    val likedAt: Long,
)

/** A song the user played; one row per song, [playedAt] is the latest time. */
@Entity(tableName = "recently_played", indices = [Index("playedAt")])
internal data class RecentlyPlayedEntity(
    @PrimaryKey val trackId: String,
    val track: StoredTrack,
    val playedAt: Long,
)

/** A search the user ran (Recent Searches). */
@Entity(tableName = "recent_search")
internal data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long,
)

/** A playlist the user made. */
@Entity(tableName = "user_playlist")
internal data class UserPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** A song in one of the user's playlists. A song is in a playlist at most once (JioSaavn's rule too). */
@Entity(tableName = "user_playlist_song", primaryKeys = ["playlistId", "trackId"], indices = [Index("playlistId", "position")])
internal data class UserPlaylistSongEntity(
    val playlistId: Long,
    val trackId: String,
    val track: StoredTrack,
    val position: Int,
)

/**
 * Something saved from JioSaavn: an album or playlist ("Save to Library"), an artist or a podcast show ("Follow").
 * Only what the library list shows is kept; opening it loads the page from JioSaavn. The kind is part of the key:
 * JioSaavn uses the same id for different things (an artist and an album can both be 1742694).
 */
@Entity(tableName = "saved_item", primaryKeys = ["id", "kind"], indices = [Index("kind", "savedAt")])
internal data class SavedItemEntity(
    val id: String,
    val kind: SavedKind,
    val title: String,
    val subtitle: String?,
    val imageUrl: String?,
    val savedAt: Long,
)

enum class SavedKind { Album, Playlist, Artist, Show }

/** What identifies a saved item; an id alone can belong to several kinds. */
data class SavedKey(val id: String, val kind: SavedKind)

internal data class PlaylistSongCount(val playlistId: Long, val songCount: Int)

internal class LibraryConverters {
    private val json = Json { ignoreUnknownKeys = true }

    @ColumnTypeConverter
    fun trackToJson(track: StoredTrack): String = json.encodeToString(StoredTrack.serializer(), track)

    @ColumnTypeConverter
    fun jsonToTrack(value: String): StoredTrack = json.decodeFromString(StoredTrack.serializer(), value)

    @ColumnTypeConverter
    fun kindToName(kind: SavedKind): String = kind.name

    @ColumnTypeConverter
    fun nameToKind(value: String): SavedKind = SavedKind.valueOf(value)
}

@Dao
internal interface LikedSongDao {
    @Query("SELECT * FROM liked_song ORDER BY likedAt DESC")
    fun all(): Flow<List<LikedSongEntity>>

    @Query("SELECT trackId FROM liked_song")
    fun ids(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM liked_song")
    suspend fun count(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM liked_song WHERE trackId = :trackId)")
    suspend fun isLiked(trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(songs: List<LikedSongEntity>)

    @Query("DELETE FROM liked_song WHERE trackId = :trackId")
    suspend fun delete(trackId: String)

    /** Adds the song if it isn't liked yet, otherwise removes it. */
    @Transaction
    suspend fun toggle(song: LikedSongEntity) {
        if (isLiked(song.trackId)) delete(song.trackId) else insert(listOf(song))
    }
}

@Dao
internal interface RecentlyPlayedDao {
    @Query("SELECT * FROM recently_played ORDER BY playedAt DESC LIMIT :limit")
    fun latest(limit: Int): Flow<List<RecentlyPlayedEntity>>

    @Upsert
    suspend fun upsert(song: RecentlyPlayedEntity)

    @Query("DELETE FROM recently_played WHERE trackId NOT IN (SELECT trackId FROM recently_played ORDER BY playedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM recently_played")
    suspend fun clear()

    @Transaction
    suspend fun record(song: RecentlyPlayedEntity, keep: Int) {
        upsert(song)
        trim(keep)
    }
}

@Dao
internal interface RecentSearchDao {
    @Query("SELECT `query` FROM recent_search ORDER BY searchedAt DESC")
    fun all(): Flow<List<String>>

    @Upsert
    suspend fun upsert(search: RecentSearchEntity)

    @Query("DELETE FROM recent_search WHERE `query` NOT IN (SELECT `query` FROM recent_search ORDER BY searchedAt DESC LIMIT :keep)")
    suspend fun trim(keep: Int)

    @Query("DELETE FROM recent_search WHERE `query` = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM recent_search")
    suspend fun clear()

    @Transaction
    suspend fun record(search: RecentSearchEntity, keep: Int) {
        upsert(search)
        trim(keep)
    }
}

@Dao
internal interface UserPlaylistDao {
    @Query("SELECT * FROM user_playlist ORDER BY updatedAt DESC")
    fun all(): Flow<List<UserPlaylistEntity>>

    @Query("SELECT * FROM user_playlist_song WHERE playlistId = :playlistId ORDER BY position")
    fun songs(playlistId: Long): Flow<List<UserPlaylistSongEntity>>

    /** The first covers of every playlist, for the library's 2x2 mosaics. */
    @Query("SELECT * FROM user_playlist_song WHERE position < 4 ORDER BY playlistId, position")
    fun firstSongs(): Flow<List<UserPlaylistSongEntity>>

    @Query("SELECT COUNT(*) FROM user_playlist_song WHERE playlistId = :playlistId")
    suspend fun songCount(playlistId: Long): Int

    @Query("SELECT playlistId, COUNT(*) AS songCount FROM user_playlist_song GROUP BY playlistId")
    fun counts(): Flow<List<PlaylistSongCount>>

    @Query("SELECT trackId FROM user_playlist_song WHERE playlistId = :playlistId")
    suspend fun trackIds(playlistId: Long): List<String>

    @Insert
    suspend fun insertPlaylist(playlist: UserPlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSongs(songs: List<UserPlaylistSongEntity>)

    @Query("SELECT name FROM user_playlist WHERE id != :exceptId")
    suspend fun namesExcept(exceptId: Long): List<String>

    @Query("UPDATE user_playlist SET name = :name, updatedAt = :at WHERE id = :id")
    suspend fun rename(id: Long, name: String, at: Long)

    @Query("UPDATE user_playlist SET updatedAt = :at WHERE id = :id")
    suspend fun touch(id: Long, at: Long)

    @Query("DELETE FROM user_playlist_song WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun deleteSong(playlistId: Long, trackId: String)

    @Query("UPDATE user_playlist_song SET position = position - 1 WHERE playlistId = :playlistId AND position > :position")
    suspend fun closeGap(playlistId: Long, position: Int)

    @Query("SELECT position FROM user_playlist_song WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun positionOf(playlistId: Long, trackId: String): Int?

    @Query("DELETE FROM user_playlist WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM user_playlist_song WHERE playlistId = :id")
    suspend fun deleteSongsOf(id: Long)

    /** Adds the songs that aren't in the playlist yet, at its end; returns how many were added. */
    @Transaction
    suspend fun addSongs(playlistId: Long, tracks: List<StoredTrack>, at: Long): Int {
        val present = trackIds(playlistId).toHashSet()
        val fresh = tracks.filter { present.add(it.id) }
        val start = songCount(playlistId)
        insertSongs(fresh.mapIndexed { i, t -> UserPlaylistSongEntity(playlistId, t.id, t, start + i) })
        if (fresh.isNotEmpty()) touch(playlistId, at)
        return fresh.size
    }

    @Transaction
    suspend fun removeSong(playlistId: Long, trackId: String, at: Long) {
        val position = positionOf(playlistId, trackId) ?: return
        deleteSong(playlistId, trackId)
        closeGap(playlistId, position)
        touch(playlistId, at)
    }

    @Transaction
    suspend fun delete(id: Long) {
        deleteSongsOf(id)
        deletePlaylist(id)
    }
}

@Dao
internal interface SavedItemDao {
    @Query("SELECT * FROM saved_item ORDER BY savedAt DESC")
    fun all(): Flow<List<SavedItemEntity>>

    @Query("SELECT id, kind FROM saved_item")
    fun keys(): Flow<List<SavedKey>>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_item WHERE id = :id AND kind = :kind)")
    suspend fun isSaved(id: String, kind: SavedKind): Boolean

    @Insert
    suspend fun insert(item: SavedItemEntity)

    @Query("DELETE FROM saved_item WHERE id = :id AND kind = :kind")
    suspend fun delete(id: String, kind: SavedKind)

    /** Adds the item if it isn't saved yet, otherwise removes it. */
    @Transaction
    suspend fun toggle(item: SavedItemEntity) {
        if (isSaved(item.id, item.kind)) delete(item.id, item.kind) else insert(item)
    }
}

/** Version 2 keys saved items by id and kind. SQLite can't change a primary key, so the table is made again and filled. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE `saved_item_new` (`id` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`subtitle` TEXT, `imageUrl` TEXT, `savedAt` INTEGER NOT NULL, PRIMARY KEY(`id`, `kind`))",
        )
        connection.execSQL(
            "INSERT INTO `saved_item_new` (`id`, `kind`, `title`, `subtitle`, `imageUrl`, `savedAt`) " +
                "SELECT `id`, `kind`, `title`, `subtitle`, `imageUrl`, `savedAt` FROM `saved_item`",
        )
        connection.execSQL("DROP TABLE `saved_item`")
        connection.execSQL("ALTER TABLE `saved_item_new` RENAME TO `saved_item`")
        connection.execSQL("CREATE INDEX `index_saved_item_kind_savedAt` ON `saved_item` (`kind`, `savedAt`)")
    }
}

@Database(
    entities = [
        LikedSongEntity::class, RecentlyPlayedEntity::class, RecentSearchEntity::class,
        UserPlaylistEntity::class, UserPlaylistSongEntity::class, SavedItemEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@ColumnTypeConverters(LibraryConverters::class)
internal abstract class LibraryDatabase : RoomDatabase() {
    abstract fun likedSongs(): LikedSongDao
    abstract fun recentlyPlayed(): RecentlyPlayedDao
    abstract fun recentSearches(): RecentSearchDao
    abstract fun playlists(): UserPlaylistDao
    abstract fun savedItems(): SavedItemDao

    companion object {
        private const val FILE_NAME = "library.db"

        fun create(context: Context): LibraryDatabase =
            Room.databaseBuilder<LibraryDatabase>(context, FILE_NAME)
                .setDriver(AndroidSQLiteDriver())
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
