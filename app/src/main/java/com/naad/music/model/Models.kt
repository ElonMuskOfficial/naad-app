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

/**
 * A song's credits and facts for the Song Details sheet, from `song.getDetails`: the song itself, its language
 * (`hindi`), the music directors, lyricists, singers and actors (`more_info.artistMap.artists` by `role`, in the API's
 * order), the copyright line and the song's JioSaavn page link.
 */
data class SongDetails(
    val track: Track,
    val language: String? = null,
    val music: List<String> = emptyList(),
    val lyricists: List<String> = emptyList(),
    val singers: List<String> = emptyList(),
    val starring: List<String> = emptyList(),
    val copyright: String? = null,
    val shareUrl: String? = null,
)

data class Album(
    override val id: String,
    val title: String,
    val artists: String,
    val year: String?,
    override val imageUrl: String?,
    /** JioSaavn's own line under the title in its rows, when it sends one. */
    val subtitle: String? = null,
    val songCount: Int? = null,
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
    /** JioSaavn's own line under the title ("Just Updated", "217 Followers"), when it sends one. */
    val subtitle: String? = null,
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
    /** JioSaavn's line under the row title ("Most heard in India"), when it sends one. */
    val subtitle: String? = null,
    /** JioSaavn's layout hint for the row (`SS_Condensed`: one row, `SS_Condensed_Double`: two rows). */
    val scrollType: String? = null,
)

/** A row's full list, as a module's `view_more` describes it: the call, and the names of its page and size parameters. */
data class MoreLink(val call: String, val pageParam: String, val sizeParam: String)

enum class SearchType { Songs, Albums, Artists, Playlists }

/** A group of [TopResults]; [searchType] is the filter its "See all" opens, null for podcasts (JioSaavn has no paged podcast search). */
enum class SearchGroupKind(val searchType: SearchType?) {
    Songs(SearchType.Songs),
    Albums(SearchType.Albums),
    Artists(SearchType.Artists),
    Playlists(SearchType.Playlists),
    Podcasts(null),
}

data class SearchGroup(val kind: SearchGroupKind, val items: List<MediaEntity>)

/**
 * What JioSaavn's autocomplete (`autocomplete.get`) finds for a query: the top result, then its groups in JioSaavn's
 * order (the order changes with the query). The top result is not repeated in its group.
 */
data class TopResults(val top: MediaEntity?, val groups: List<SearchGroup>) {
    val isEmpty: Boolean get() = top == null && groups.isEmpty()
}

data class SearchPage(val type: SearchType, val total: Int, val items: List<MediaEntity>)

/**
 * [sections] are JioSaavn's rows for the page (You Might Like, Top Albums from Same Year, …) in its order, with the
 * album's Artists row (built from its songs) where JioSaavn places it; without the album itself. [shareUrl] is the
 * album's JioSaavn page.
 */
data class AlbumDetails(
    val album: Album,
    val copyright: String?,
    val tracks: List<Track>,
    val sections: List<Section> = emptyList(),
    val shareUrl: String? = null,
)

data class ArtistDetails(
    val artist: Artist,
    val subtitle: String?,
    val topSongs: List<Track>,
    /** How many songs the artist has in all ([topSongs] is the first few); null if the API didn't say. */
    val songCount: Int? = null,
    val topAlbums: List<Album>,
    /**
     * JioSaavn's other rows for the artist in its order (Just *artist*, Featured In, Top Albums, Singles, Latest
     * Releases); Top Songs is [topSongs].
     */
    val sections: List<Section> = emptyList(),
    val followerCount: Long? = null,
    /** JioSaavn's verified mark. */
    val isVerified: Boolean = false,
    /** The artist's main language (`dominantLanguage`), for the artist station. */
    val language: String? = null,
    /** Whether JioSaavn has an artist station for them (`isRadioPresent`). */
    val hasRadio: Boolean = false,
    val shareUrl: String? = null,
)

data class PlaylistDetails(
    val playlist: Playlist,
    val description: String?,
    val tracks: List<Track>,
    /** JioSaavn's rows for the page (Related Playlist, Currently Trending Playlists, and Artists from its songs). */
    val sections: List<Section> = emptyList(),
    /** Who made it: "JioSaavn" for editorial playlists. */
    val owner: String? = null,
    val followerCount: Long? = null,
    val shareUrl: String? = null,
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

// --- Podcasts and Browse (Phase 6.2) ---

/**
 * A JioSaavn podcast ("show"). Cards (Podcasts tab, channel rows) fill only the first fields; [ShowDetails] fills the
 * rest. [imageUrl] is the square cover; [bannerUrl] is the wide banner JioSaavn also has (no size token, so [sized]
 * leaves it alone), for a hero row drawn as a banner.
 */
data class PodcastShow(
    override val id: String,
    val title: String,
    /** The host names JioSaavn puts on a few cards; null for most shows, so the UI picks its own fallback. */
    val subtitle: String?,
    override val imageUrl: String?,
    val bannerUrl: String? = null,
    val description: String? = null,
    /** The show's label, e.g. "Omny Studios (OG)". Null when JioSaavn only has its placeholder "Podcaster". */
    val publisher: String? = null,
    val followerCount: Long? = null,
    /** Episodes in the season the details were loaded for (JioSaavn counts per season), not in the whole show. */
    val episodeCount: Int? = null,
    val seasons: List<PodcastSeason> = emptyList(),
) : MediaEntity

/** One season of a show; [number] is what `show(…, season)` and `showEpisodes(…, season, …)` take. */
data class PodcastSeason(val number: Int, val title: String, val episodeCount: Int?)

/**
 * One podcast episode. It plays like a song: [toTrack] gives a [Track] with the same `saavn:` id, and the usual
 * `resolveStream` (`song.getDetails`) finds its audio. No description is kept: JioSaavn repeats the show's description
 * on every episode. No episode number either: JioSaavn's `episode_number` is just the position in the list it came in.
 */
data class PodcastEpisode(
    val id: String,
    val title: String,
    val showId: String,
    val showTitle: String,
    val seasonNumber: Int?,
    /** `2025-09-23`. Often the same for a whole season, which JioSaavn uploads at once. */
    val releaseDate: String?,
    val durationSec: Int,
    val imageUrl: String?,
    val playCount: Long?,
    val explicit: Boolean = false,
) {
    /** For the player and the queue: the show stands in for the artist; there is no album to open. */
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artists = showTitle,
        album = null,
        albumId = null,
        durationSec = durationSec,
        imageUrl = imageUrl,
        explicit = explicit,
        playCount = playCount,
        releaseDate = releaseDate,
    )
}

/**
 * A show's page: the show with its seasons, the season shown ([season], the latest unless one was asked for) and the
 * first page of its episodes, newest first.
 */
data class ShowDetails(val show: PodcastShow, val season: Int?, val episodes: List<PodcastEpisode>)

/**
 * A row of the Podcasts tab or of a Browse channel: a [Section] plus what those pages add. [scrollType] is JioSaavn's
 * layout hint as sent (`SS_CONDENSED`, `SS_Basic`, `SS_Basic_Double`, `SS_Widescreen`, …); the UI decides what to make
 * of it.
 */
data class BrowseRow(val section: Section, val subtitle: String?, val scrollType: String?)

/** A Browse tile: one of JioSaavn's channels (moods, genres, decades). [badge] is e.g. "NEW"; [kind] is `mood`/`genre`/…. */
data class Channel(
    val id: String,
    val title: String,
    val imageUrl: String?,
    val badge: String?,
    val kind: String?,
    /** The channel's JioSaavn page, for Share. */
    val shareUrl: String? = null,
)

/** A channel's page: its rows in JioSaavn's order, and the editor's note JioSaavn shows above them, if any. */
data class ChannelPage(
    val channel: Channel,
    val description: String?,
    val editorsNote: String?,
    val followerCount: Long?,
    val rows: List<BrowseRow>,
)
