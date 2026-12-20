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
    /** Marked explicit by JioSaavn; lists show an "E" badge. */
    val explicit: Boolean = false,
    /** JioSaavn's play count, the record label, the release date (`2022-10-06`, or just a year) and the composer. */
    val playCount: Long? = null,
    val label: String? = null,
    val releaseDate: String? = null,
    val composer: String? = null,
    /**
     * JioSaavn's `has_lyrics`: false means no lyrics (checked on 19 songs, none had any), true means there may be some
     * (2 of 3 checked had none), null means unknown (songs saved before this was kept).
     */
    val hasLyrics: Boolean? = null,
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

/**
 * A JioSaavn radio station (home rows "Radio Stations" and "Recommended Artist Stations"). Playing one asks JioSaavn
 * for its songs; there is no page to open. [name] is what the station is created from: the station's name for a
 * featured station, the artist's name for an artist station.
 */
data class RadioStation(
    override val id: String,
    val title: String,
    val subtitle: String?,
    override val imageUrl: String?,
    val kind: Kind,
    val name: String,
    val language: String?,
) : MediaEntity {
    enum class Kind { Featured, Artist }
}

/** A started radio station: its id, for asking it for more songs, and its first songs. */
data class StationStart(val stationId: String, val tracks: List<Track>)

/**
 * A titled row of a page (home, or the rows below an album, playlist or artist), as JioSaavn names and orders them.
 * [key] is JioSaavn's id for the row (`new_albums`, `charts`, …), which stays put when the title changes. [more] is
 * where its full list comes from, when JioSaavn offers one ("See all").
 */
data class Section(
    val title: String,
    val items: List<MediaEntity>,
    val key: String? = null,
    val more: MoreLink? = null,
)

/** A row's full list, as a module's `view_more` describes it: the call, and the names of its page and size parameters. */
data class MoreLink(val call: String, val pageParam: String, val sizeParam: String)

enum class SearchType { Songs, Albums, Artists, Playlists }

/** One autocomplete line: what to show, what kind of thing it is (searching it uses that tab) and a short detail. */
data class Suggestion(val title: String, val type: SearchType, val detail: String?)

data class SearchPage(val type: SearchType, val total: Int, val items: List<MediaEntity>)

/** [sections] are JioSaavn's rows for the page (You Might Like, Top Albums from Same Year, …), empty if they failed. */
data class AlbumDetails(
    val album: Album,
    val copyright: String?,
    val tracks: List<Track>,
    val sections: List<Section> = emptyList(),
)

data class ArtistDetails(
    val artist: Artist,
    val subtitle: String?,
    val topSongs: List<Track>,
    /** How many songs the artist has in all ([topSongs] is the first few); null if the API didn't say. */
    val songCount: Int? = null,
    val topAlbums: List<Album>,
    /** JioSaavn's other rows for the artist (Just *artist*, Featured In, Singles, Latest Releases). */
    val sections: List<Section> = emptyList(),
)

data class PlaylistDetails(
    val playlist: Playlist,
    val description: String?,
    val tracks: List<Track>,
    /** JioSaavn's rows for the page (Related Playlist, Currently Trending Playlists). */
    val sections: List<Section> = emptyList(),
)

/**
 * A song's lyrics. [synced] lyrics have a start time on every line, so the player can follow along; plain ones have
 * none. [copyright] is JioSaavn's credit line, shown under them.
 */
data class Lyrics(val lines: List<LyricLine>, val synced: Boolean, val copyright: String?)

/** One line of lyrics; [startMs] is null for plain (untimed) lyrics. */
data class LyricLine(val startMs: Long?, val text: String)

/** One page of a longer song list, and how many songs the whole list has. */
data class SongPage(val tracks: List<Track>, val total: Int)

/** The largest artwork JioSaavn serves; bigger size tokens return 404. */
const val MAX_ARTWORK_PX = 500

/** Replaces the `NNNxNNN` size token in a JioSaavn image URL. */
fun String.sized(px: Int): String = replace(IMAGE_SIZE_TOKEN, "${px}x$px")

private val IMAGE_SIZE_TOKEN = Regex("""\d+x\d+(?=\.[A-Za-z0-9]+(?:\?.*)?$)""")
