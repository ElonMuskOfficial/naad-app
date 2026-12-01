package com.naad.music.model

/**
 * Domain models. All ids use the `saavn:<id>` form (see JioSaavnMapper); image URLs keep JioSaavn's
 * size token (e.g. `-150x150.webp`) and are resized at the call site with [sized].
 */
sealed interface MediaEntity {
    val id: String
    val imageUrl: String?
}

data class Track(
    override val id: String,
    val title: String,
    /** The artists as one line of text, for display. */
    val artists: String,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    override val imageUrl: String?,
    /**
     * The main artists one by one, so each can open its own page. Empty when the API gave no artist ids, and for
     * songs saved before ids were kept: those show [artists] as plain text.
     */
    val artistRefs: List<ArtistRef> = emptyList(),
) : MediaEntity

/** One artist of a song: enough to show the name and open the artist's page. */
data class ArtistRef(val id: String, val name: String)

data class Album(
    override val id: String,
    val title: String,
    val artists: String,
    val year: String?,
    override val imageUrl: String?,
) : MediaEntity

data class Artist(
    override val id: String,
    val name: String,
    override val imageUrl: String?,
) : MediaEntity

data class Playlist(
    override val id: String,
    val title: String,
    val songCount: Int?,
    override val imageUrl: String?,
) : MediaEntity

/** A home-feed row. */
data class Section(val title: String, val items: List<MediaEntity>)

enum class SearchType { Songs, Albums, Artists, Playlists }

/** One autocomplete line: what to show, what kind of thing it is (searching it uses that tab) and a short detail. */
data class Suggestion(val title: String, val type: SearchType, val detail: String?)

data class SearchPage(val type: SearchType, val total: Int, val items: List<MediaEntity>)

data class AlbumDetails(val album: Album, val copyright: String?, val tracks: List<Track>)

data class ArtistDetails(
    val artist: Artist,
    val subtitle: String?,
    val topSongs: List<Track>,
    val topAlbums: List<Album>,
)

data class PlaylistDetails(val playlist: Playlist, val description: String?, val tracks: List<Track>)

/** The largest artwork JioSaavn serves; bigger size tokens return 404. */
const val MAX_ARTWORK_PX = 500

/** Replaces the `NNNxNNN` size token in a JioSaavn image URL. */
fun String.sized(px: Int): String = replace(IMAGE_SIZE_TOKEN, "${px}x$px")

private val IMAGE_SIZE_TOKEN = Regex("""\d+x\d+(?=\.[A-Za-z0-9]+(?:\?.*)?$)""")
