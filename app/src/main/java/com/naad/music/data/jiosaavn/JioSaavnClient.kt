package com.naad.music.data.jiosaavn

import android.net.Uri
import androidx.core.net.toUri
import com.naad.music.data.SourceError
import com.naad.music.data.SourceResult
import com.naad.music.data.flatMap
import com.naad.music.data.jiosaavn.dto.ArtistPageDto
import com.naad.music.data.jiosaavn.dto.ItemDto
import com.naad.music.data.jiosaavn.dto.ListDetailsDto
import com.naad.music.data.jiosaavn.dto.SearchResponseDto
import com.naad.music.data.map
import com.naad.music.model.AlbumDetails
import com.naad.music.model.ArtistDetails
import com.naad.music.model.PlaylistDetails
import com.naad.music.model.RadioStation
import com.naad.music.model.StationStart
import com.naad.music.model.SearchPage
import com.naad.music.model.SearchType
import com.naad.music.model.TopResults
import com.naad.music.model.Lyrics
import com.naad.music.model.MediaEntity
import com.naad.music.model.MoreLink
import com.naad.music.model.Section
import com.naad.music.model.SongDetails
import com.naad.music.model.SongPage
import com.naad.music.model.Track
import com.naad.music.data.jiosaavn.dto.ChannelDto
import com.naad.music.data.jiosaavn.dto.ShowItemDto
import com.naad.music.data.jiosaavn.dto.ShowPageDto
import com.naad.music.model.Channel
import com.naad.music.model.ChannelPage
import com.naad.music.model.PodcastEpisode
import com.naad.music.model.PodcastShow
import com.naad.music.model.ShowDetails
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.OkHttpClient

/** JioSaavn's music languages as of 2026-12-19, for when the live list can't be fetched. */
val KNOWN_LANGUAGES = listOf(
    "hindi", "tamil", "telugu", "marathi", "gujarati", "english", "bengali", "kannada", "bhojpuri", "punjabi",
    "malayalam", "urdu", "rajasthani", "odia", "assamese", "haryanvi", "sanskrit",
)

/** The one JioSaavn source; returns domain models, never DTOs. */
class JioSaavnClient internal constructor(
    private val http: JioSaavnHttp,
    private val json: Json,
) {
    /** [languages] gives the `L` cookie (music languages) for each call; see `LanguageStore`. */
    constructor(client: OkHttpClient, json: Json, userAgent: String, languages: (suspend () -> String?)? = null) :
        this(JioSaavnHttp(client, json, userAgent, languages = languages), json)

    /**
     * Called at play time from Media3's ResolvingDataSource: the [kbps] URL, 320 unless the CDN has no such file
     * for this song (see `StreamQuality`).
     */
    suspend fun resolveStream(trackId: String, kbps: Int = 320): SourceResult<Uri> =
        resolveStreamUrl(trackId, kbps).map { it.toUri() }

    internal suspend fun resolveStreamUrl(trackId: String, kbps: Int = 320): SourceResult<String> {
        val rawId = stripIdPrefix(trackId)
        return http.get("song.getDetails", mapOf("pids" to rawId)).flatMap { body ->
            val song = findSong(body, rawId) ?: return@flatMap bad()
            val encrypted = song.more_info?.encrypted_media_url?.takeIf { it.isNotBlank() }
                ?: return@flatMap bad()
            val direct = JioSaavnStreamResolver.decrypt(encrypted) ?: return@flatMap bad()
            SourceResult.Success(JioSaavnStreamResolver.toBitrate(direct, kbps))
        }
    }

    /** A song with its credits (`song.getDetails`), for the Song Details sheet and the song's share link. */
    suspend fun songDetails(trackId: String): SourceResult<SongDetails> {
        val rawId = stripIdPrefix(trackId)
        return http.get("song.getDetails", mapOf("pids" to rawId)).flatMap { body ->
            findSong(body, rawId)?.toSongDetails()?.let { SourceResult.Success(it) } ?: bad()
        }
    }

    /**
     * JioSaavn's home feed as the website gets it (`webapi.getLaunchData` on the web host): every section, with the
     * server's titles and order from its `modules`. If that fails or comes back empty, the app feed (`app.getLaunchData`)
     * with the four fixed sections of v1 is used instead, except without a connection, where it would only fail too.
     */
    suspend fun home(): SourceResult<List<Section>> {
        val web = http.get("webapi.getLaunchData", web = true)
        if (web is SourceResult.Success) {
            val sections = moduleSections(web.value)
            if (sections.isNotEmpty()) return SourceResult.Success(sections)
        } else if (web is SourceResult.Failure && web.error == SourceError.Network) {
            return web
        }
        return http.get("app.getLaunchData", mapOf("user_stage" to "0", "p" to "1", "n" to "10")).flatMap { body ->
            val sections = launchSections(body)
            if (sections.isEmpty()) bad() else SourceResult.Success(sections)
        }
    }

    /**
     * Starts [station]: it is created (`webradio.createFeaturedStation` or `createArtistStation`) and asked for its
     * first batch. The station id comes back too, so autoplay can keep asking the same station for more.
     */
    suspend fun startStation(station: RadioStation): SourceResult<StationStart> {
        val created = when (station.kind) {
            RadioStation.Kind.Featured -> http.get(
                "webradio.createFeaturedStation",
                buildMap {
                    put("name", station.name)
                    station.language?.let { put("language", it) }
                },
            )
            RadioStation.Kind.Artist -> http.get(
                "webradio.createArtistStation",
                buildMap {
                    put("name", station.name)
                    put("query", station.name)
                    station.language?.let { put("language", it) }
                },
            )
        }
        return created.flatMap { body ->
            val id = (body["stationid"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@flatMap bad()
            radioTracks(id, first = true).map { StationStart(id, it) }
        }
    }

    /**
     * One page of results (`n=20`), [page] counting from 1. The song search never runs out (a page far past `total` still
     * returns songs), so callers stop at [SearchPage.total].
     */
    suspend fun search(query: String, type: SearchType, page: Int = 1): SourceResult<SearchPage> {
        val response = when (type) {
            SearchType.Songs -> http.get(
                "search.getResults",
                mapOf("q" to query, "p" to page.toString(), "n" to PAGE_SIZE),
            )
            else -> http.get(
                "search.getMoreResults",
                mapOf(
                    "query" to query,
                    "p" to page.toString(),
                    "n" to PAGE_SIZE,
                    "params" to """{"type":"${type.name.lowercase()}"}""",
                ),
            )
        }
        return response.flatMap { body ->
            decode<SearchResponseDto>(body).map { dto ->
                val items = dto.results.mapNotNull { it.toEntity() }
                SearchPage(type, total = dto.total?.toIntOrNull() ?: items.size, items = items)
            }
        }
    }

    /**
     * JioSaavn's top results for [query] (`autocomplete.get`), as Search shows them while typing and under "All": the
     * top result, then songs, albums, artists, playlists and podcasts in JioSaavn's order (see [topResults]). Not
     * retried: it is asked again as the user types.
     */
    suspend fun autocomplete(query: String): SourceResult<TopResults> =
        http.get("autocomplete.get", mapOf("query" to query), retry = false).map { topResults(it, json) }

    suspend fun album(albumId: String): SourceResult<AlbumDetails> =
        http.get("content.getAlbumDetails", mapOf("albumid" to stripIdPrefix(albumId))).flatMap { body ->
            decode<ListDetailsDto>(body).flatMap { dto ->
                val album = dto.asItem().toAlbum() ?: return@flatMap bad()
                val artists = Section(ARTISTS_ROW, songArtists(dto.list), key = ARTISTS_KEY)
                SourceResult.Success(
                    AlbumDetails(
                        album = album,
                        copyright = copyrightText(dto.more_info?.copyright_text),
                        tracks = dto.list.mapNotNull { it.toTrack() },
                        sections = pageSections(pageToken(dto.perma_url), "album", own = listOf(artists), selfId = album.id),
                        shareUrl = dto.perma_url?.takeIf { it.startsWith("https://") },
                    ),
                )
            }
        }

    suspend fun artist(artistId: String): SourceResult<ArtistDetails> =
        http.get("artist.getArtistPageDetails", mapOf("artistId" to stripIdPrefix(artistId))).flatMap { body ->
            decode<ArtistPageDto>(body).flatMap { dto ->
                val artist = ItemDto(id = dto.artistId, name = dto.name, image = dto.image).toArtist()
                    ?: return@flatMap bad()
                val topAlbums = dto.topAlbums?.albums.orEmpty().mapNotNull { it.toAlbum() }
                SourceResult.Success(
                    ArtistDetails(
                        artist = artist,
                        subtitle = dto.subtitle?.takeIf { it.isNotBlank() },
                        topSongs = dto.topSongs?.songs.orEmpty().mapNotNull { it.toTrack() },
                        songCount = dto.topSongs?.total?.toIntOrNull(),
                        topAlbums = topAlbums,
                        // The page's Top Albums module points at the artist call's own albums (source "client").
                        sections = pageSections(
                            pageToken(dto.urls?.songs),
                            "artist",
                            own = listOf(Section(TOP_ALBUMS_ROW, topAlbums, key = TOP_ALBUMS_KEY)),
                            selfId = artist.id,
                        ),
                        followerCount = dto.follower_count?.toLongOrNull(),
                        isVerified = dto.isVerified == "true",
                        language = dto.dominantLanguage?.takeIf { it.isNotBlank() },
                        hasRadio = dto.isRadioPresent == "true",
                        shareUrl = dto.urls?.songs?.takeIf { it.startsWith("https://") },
                    ),
                )
            }
        }

    /**
     * The music languages JioSaavn offers, as it names them (`hindi`, `punjabi`, …), in its order: the keys of the
     * per-language weekly charts in `webapi.getConfigDetailsCSR`. Falls back to [KNOWN_LANGUAGES] if that fails.
     */
    suspend fun languages(): List<String> {
        val body = (http.get("webapi.getConfigDetailsCSR", retry = false) as? SourceResult.Success)?.value
        val keys = (body?.get("weeklyTop15") as? JsonObject)?.keys?.toList().orEmpty()
            .map { it.trim().lowercase() }.filter { it.isNotEmpty() && it.all(Char::isLetter) }
        return keys.ifEmpty { KNOWN_LANGUAGES }
    }

    /**
     * JioSaavn's rows for a song (You Might Like, Top Songs By Same Artists, Currently Trending, …): the song's page link
     * from `song.getDetails` gives the `webapi.get` token, then the page's modules are fetched like any page's. Empty if
     * JioSaavn has none.
     */
    suspend fun songSections(trackId: String): SourceResult<List<Section>> {
        val rawId = stripIdPrefix(trackId)
        return http.get("song.getDetails", mapOf("pids" to rawId)).flatMap { body ->
            val token = pageToken(findSong(body, rawId)?.perma_url) ?: return@flatMap bad()
            // Here the rows are the whole content (Related), so a failed page is an error with Retry, not "nothing".
            pageSectionsResult(token, "song")
        }
    }

    /**
     * A song's lyrics, in this order:
     * 1. time-synced (`subtitles_cdn_uri`, LRC) from the android call;
     * 2. plain text (`lyrics_cdn_uri`) from the android call;
     * 3. plain text from the web call (`lyrics.getLyrics` on the web host, `lyrics` field). The android call answers
     *    "Invalid CDN Signature" for most songs (28 of 30 checked on 2026-12-19, Saiyaara among them, even with
     *    `has_lyrics: true`), while the web call has their lyrics.
     * The android links are signed and expire within minutes, so they are fetched right away and never kept.
     * `Success(null)` means the song has no lyrics anywhere; a failed download is reported so it can be retried. If the
     * android call can't reach the network, that is reported at once: the web call would only fail too.
     */
    suspend fun lyrics(trackId: String): SourceResult<Lyrics?> {
        val rawId = stripIdPrefix(trackId)
        var failure: SourceResult.Failure? = null
        when (val result = http.get("lyrics.getLyrics", mapOf("lyrics_id" to rawId))) {
            is SourceResult.Success -> {
                val body = result.value
                fun link(key: String) = (body[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.startsWith("https://") }
                val copyright = lyricsCopyright(body)
                link("subtitles_cdn_uri")?.let { url ->
                    when (val text = http.fetchText(url)) {
                        is SourceResult.Success -> parseLrc(text.value).takeIf { it.isNotEmpty() }
                            ?.let { return SourceResult.Success(Lyrics(it, synced = true, copyright = copyright)) }
                        is SourceResult.Failure -> failure = text
                    }
                }
                link("lyrics_cdn_uri")?.let { url ->
                    when (val text = http.fetchText(url)) {
                        is SourceResult.Success -> parsePlainLyrics(text.value).takeIf { it.isNotEmpty() }
                            ?.let { return SourceResult.Success(Lyrics(it, synced = false, copyright = copyright)) }
                        is SourceResult.Failure -> failure = text
                    }
                }
            }
            is SourceResult.Failure -> {
                if (result.error == SourceError.Network) return result
                // "Invalid CDN Signature" is how the android call says it has nothing; the web call may still have them.
                val error = result.error
                val noLyricsHere = error is SourceError.Api && error.message?.contains("CDN Signature", ignoreCase = true) == true
                if (!noLyricsHere) failure = result
            }
        }
        when (val web = http.get("lyrics.getLyrics", mapOf("lyrics_id" to rawId), web = true)) {
            is SourceResult.Success -> {
                val text = (web.value["lyrics"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                parsePlainLyrics(text).takeIf { it.isNotEmpty() }
                    ?.let { return SourceResult.Success(Lyrics(it, synced = false, copyright = lyricsCopyright(web.value))) }
            }
            is SourceResult.Failure -> {
                val error = web.error
                val none = error is SourceError.Api && error.message?.contains("CDN Signature", ignoreCase = true) == true
                if (!none && failure == null) failure = web
            }
        }
        return failure ?: SourceResult.Success(null)
    }

    private fun lyricsCopyright(body: JsonObject): String? =
        (body["lyrics_copyright"] as? JsonPrimitive)?.contentOrNull?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * One page of all the artist's songs, [ARTIST_SONGS_PAGE] at a time, most popular first; [page] counts from 0.
     * `artist.getArtistPageDetails` takes the numeric id here (the token returns no songs) and pages with `page`.
     */
    suspend fun artistSongs(artistId: String, page: Int): SourceResult<SongPage> =
        http.get(
            "artist.getArtistPageDetails",
            mapOf(
                "artistId" to stripIdPrefix(artistId),
                "n_song" to ARTIST_SONGS_PAGE.toString(),
                "n_album" to "0",
                "page" to page.toString(),
            ),
        ).flatMap { body ->
            decode<ArtistPageDto>(body).map { dto ->
                val tracks = dto.topSongs?.songs.orEmpty().mapNotNull { it.toTrack() }
                SongPage(tracks, total = dto.topSongs?.total?.toIntOrNull() ?: tracks.size)
            }
        }

    /**
     * The whole playlist, 100 songs per request: the first page has the details and the total (`list_count`); later
     * pages are fetched until that many songs are in, a page comes back empty or adds nothing new (in case the API
     * ignores `p` and repeats a page), or [MAX_PLAYLIST_PAGES] is reached. A later page that fails ends the list there,
     * marked [PlaylistDetails.incomplete], so a big playlist still opens with what loaded.
     */
    suspend fun playlist(playlistId: String): SourceResult<PlaylistDetails> {
        val rawId = stripIdPrefix(playlistId)
        return playlistPage(rawId, page = 1).flatMap { dto ->
            val item = dto.asItem()
            val playlist = item.toPlaylist() ?: return@flatMap bad()
            val total = dto.list_count?.toIntOrNull() ?: playlist.songCount ?: 0
            val items = dto.list.filter { it.toTrack() != null }.toMutableList()
            val seen = items.mapTo(HashSet()) { it.id }
            var page = 1
            var incomplete = false
            while (items.size < total && page < MAX_PLAYLIST_PAGES) {
                page++
                val result = playlistPage(rawId, page)
                if (result !is SourceResult.Success) {
                    incomplete = true
                    break
                }
                val more = result.value.list.filter { it.toTrack() != null && seen.add(it.id) }
                if (more.isEmpty()) break
                items += more
            }
            val tracks = items.mapNotNull { it.toTrack() }
            SourceResult.Success(
                PlaylistDetails(
                    playlist = playlist.copy(songCount = playlist.songCount ?: dto.list_count?.toIntOrNull()),
                    description = cleanDescription(dto.header_desc),
                    tracks = tracks,
                    sections = pageSections(
                        pageToken(dto.perma_url),
                        "playlist",
                        own = listOf(Section(ARTISTS_ROW, songArtists(items), key = ARTISTS_KEY)),
                        selfId = playlist.id,
                    ),
                    owner = ownerName(dto.more_info?.firstname, dto.more_info?.lastname),
                    followerCount = dto.more_info?.follower_count?.toLongOrNull(),
                    shareUrl = dto.perma_url?.takeIf { it.startsWith("https://") },
                    incomplete = incomplete,
                ),
            )
        }
    }

    /**
     * A radio station seeded with [trackIds]; returns its id for [radioTracks]. JioSaavn has a call for each case, and
     * its own app uses both:
     * - one song: `webradio.createStation` with its `pid`, the station made for a single song. A queue station with one
     *   seed mostly plays that song's singer (19 of the first 20 songs for "Kesariya", against 13 from this one);
     * - several: `webradio.createEntityStation` with `entity_type=queue` and the ids as a JSON array.
     */
    suspend fun queueStation(trackIds: List<String>): SourceResult<String> {
        val ids = trackIds.map(::stripIdPrefix)
        val single = ids.singleOrNull()
        val response = if (single != null) {
            http.get("webradio.createStation", mapOf("pid" to single))
        } else {
            val array = JsonArray(ids.map(::JsonPrimitive)).toString()
            http.get("webradio.createEntityStation", mapOf("entity_type" to "queue", "entity_id" to array))
        }
        return response.flatMap { body ->
            val id = (body["stationid"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            if (id == null) bad() else SourceResult.Success(id)
        }
    }

    /**
     * The station's next [count] songs; every call returns new ones. [first] is true on a station's first call, as the
     * official app sends it. The answer is an object keyed "0", "1", … whose values hold `song`. A station the server no
     * longer knows answers `{"stationid":"","error":"…"}` (a string, which [JioSaavnHttp] does not treat as an error), so
     * that is checked here.
     */
    suspend fun radioTracks(stationId: String, first: Boolean, count: Int = RADIO_BATCH): SourceResult<List<Track>> =
        http.get(
            "webradio.getSong",
            mapOf("stationid" to stationId, "k" to count.toString(), "first_fetch" to if (first) "1" else "0"),
        ).flatMap { body ->
            (body["error"] as? JsonPrimitive)?.contentOrNull?.let { message ->
                return@flatMap SourceResult.Failure(SourceError.Api(code = null, message = message))
            }
            val tracks = body.entries
                .mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to value } }
                .sortedBy { it.first }
                .mapNotNull { (_, value) -> (value as? JsonObject)?.get("song")?.let(::itemOrNull)?.toTrack() }
            SourceResult.Success(tracks)
        }

    /**
     * Tells a station the user liked or disliked one of its songs (`webradio.likeSong` / `dislikeSong`), which steers
     * what it picks next. A dislike also answers with a replacement song, which is not used. Not retried: it's a hint.
     */
    suspend fun radioFeedback(stationId: String, trackId: String, like: Boolean): SourceResult<Unit> =
        http.get(
            if (like) "webradio.likeSong" else "webradio.dislikeSong",
            mapOf("stationid" to stationId, "pid" to stripIdPrefix(trackId)),
            retry = false,
        ).flatMap { body ->
            (body["error"] as? JsonPrimitive)?.contentOrNull?.let { message ->
                return@flatMap SourceResult.Failure(SourceError.Api(code = null, message = message))
            }
            SourceResult.Success(Unit)
        }

    private fun itemOrNull(element: JsonElement): ItemDto? = try {
        json.decodeFromJsonElement(ItemDto.serializer(), element)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private suspend fun playlistPage(rawId: String, page: Int): SourceResult<ListDetailsDto> =
        http.get(
            "playlist.getDetails",
            mapOf("listid" to rawId, "p" to page.toString(), "n" to PLAYLIST_PAGE_SIZE),
        ).flatMap { decode<ListDetailsDto>(it) }

    /**
     * JioSaavn's extra rows for an album, playlist or artist page: `webapi.get` (web host) for the page's `modules`,
     * then [moduleSections]. These rows are a bonus, so any failure gives no rows rather than failing the page. The
     * page's own data (`list`, `artists`, and the artist's songs and albums, marked `client`) is already shown and skipped.
     */
    private suspend fun pageSections(
        token: String?,
        type: String,
        own: List<Section> = emptyList(),
        selfId: String? = null,
    ): List<Section> {
        val sections = token?.let { (pageSectionsResult(it, type, own, selfId) as? SourceResult.Success)?.value }
        // Without the page's modules, its own rows still show, after the songs.
        return sections ?: own.filter { it.items.isNotEmpty() }
    }

    /** [pageSections], keeping a failed `webapi.get` call as a failure. */
    private suspend fun pageSectionsResult(
        token: String,
        type: String,
        own: List<Section> = emptyList(),
        selfId: String? = null,
    ): SourceResult<List<Section>> {
        // The smallest page: only the modules and the data they point at are used.
        val params = mapOf("token" to token, "type" to type, "p" to "1", "n" to "1", "n_song" to "1", "n_album" to "1")
        return http.get("webapi.get", params, retry = false, web = true).map { moduleSections(it, own, selfId) }
    }

    /**
     * Rows from a response's `modules` map, in the server's `position` order and with its titles. A module's `source` is
     * either a key of the same response holding its items, or another call to make with `source_params` (run in
     * parallel, at most [MAX_PARALLEL_MODULES] at a time). A module that fails, or whose items the app can't show
     * (podcasts), is left out.
     *
     * A page passes its [own] rows (the Artists of an album or playlist, an artist's Top Albums): each takes the place
     * and title of the module with its [Section.key], and one JioSaavn has no module for goes at the end. [selfId], the
     * page's own album or playlist, is taken out of every row (Top Albums from Same Year lists the album itself).
     */
    private suspend fun moduleSections(body: JsonObject, own: List<Section> = emptyList(), selfId: String? = null): List<Section> {
        val modules = (body["modules"] as? JsonObject)?.entries.orEmpty()
            .mapNotNull { (key, value) -> (value as? JsonObject)?.let { key to it } }
            .sortedBy { (_, module) -> module.text("position")?.toIntOrNull() ?: Int.MAX_VALUE }
        val permits = Semaphore(MAX_PARALLEL_MODULES)
        return coroutineScope {
            modules.map { (key, module) ->
                async {
                    val title = module.text("title")?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() }
                        ?: return@async null
                    val source = module.text("source") ?: key
                    val ownRow = own.firstOrNull { it.key == key }
                    val entities = if (ownRow != null) {
                        ownRow.items
                    } else {
                        if (source in PAGE_OWN_SOURCES) return@async null
                        val items = body[source] ?: if ('.' in source) {
                            permits.withPermit { fetchModule(source, module["source_params"] as? JsonObject) }
                        } else {
                            null
                        }
                        itemArray(items)?.mapNotNull { itemOrNull(it)?.toEntity() }.orEmpty()
                    }.filter { it.id != selfId }
                    if (entities.isEmpty()) null else Section(
                        title, entities, key = key, more = moreLink(module),
                        subtitle = module.text("subtitle")?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() },
                        scrollType = module.text("scroll_type")?.takeIf { it.isNotBlank() },
                    )
                }
            }.awaitAll().filterNotNull()
        }.let { rows -> rows + own.filter { row -> row.key !in modules.map { it.first } && row.items.isNotEmpty() } }
    }

    /** A module's `view_more` (`{"api": …, "page_param": "p", "size_param": "n"}`), when it has one. */
    private fun moreLink(module: JsonObject): MoreLink? {
        val more = module["view_more"] as? JsonObject ?: return null
        val call = more.text("api")?.takeIf { '.' in it } ?: return null
        return MoreLink(call, more.text("page_param") ?: "p", more.text("size_param") ?: "n")
    }

    /**
     * One page (from 1) of a row's full list, [MORE_PAGE_SIZE] at a time. Most of these calls send everything on the
     * first page and then an empty list, `null` or `{"status":"error","message":"empty result"}`; past the first page
     * those all mean the end (an empty list), so only network trouble is an error there.
     */
    suspend fun moreItems(link: MoreLink, page: Int): SourceResult<List<MediaEntity>> {
        val params = mapOf(link.pageParam to page.toString(), link.sizeParam to MORE_PAGE_SIZE.toString())
        return when (val result = http.getElement(link.call, params)) {
            is SourceResult.Success ->
                SourceResult.Success(itemArray(result.value)?.mapNotNull { itemOrNull(it)?.toEntity() }.orEmpty())
            is SourceResult.Failure -> {
                val endOfList = page > 1 && (result.error is SourceError.Api || result.error == SourceError.BadPayload)
                if (endOfList) SourceResult.Success(emptyList()) else result
            }
        }
    }

    /**
     * What people search for most on JioSaavn now (`content.getTopSearches`): songs, albums, artists and playlists, each
     * with only a name and a picture.
     */
    suspend fun topSearches(): SourceResult<List<MediaEntity>> =
        http.getElement("content.getTopSearches", retry = false).map { element ->
            (element as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.let(::topSearchEntity) }
        }

    private fun topSearchEntity(item: JsonObject): MediaEntity? {
        val type = item.text("entity_type") ?: return null
        val id = item.text("entity_id")?.takeIf { it.isNotBlank() } ?: return null
        val name = item.text("entity_name")?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return ItemDto(id = id, title = name, name = name, type = type, image = item.text("image")).toEntity()
    }

    private suspend fun fetchModule(call: String, params: JsonObject?): JsonElement? {
        val query = params?.entries.orEmpty().mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }.toMap()
        return (http.getElement(call, query, retry = false) as? SourceResult.Success)?.value
    }

    /** A module's items: an array, or (`reco.getreco`) an object holding one array. */
    private fun itemArray(element: JsonElement?): JsonArray? = when (element) {
        is JsonArray -> element
        is JsonObject -> element.values.firstOrNull { it is JsonArray } as? JsonArray
        else -> null
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    // --- helpers -------------------------------------------------------------------------

    private inline fun <reified T> decode(body: JsonObject): SourceResult<T> = try {
        SourceResult.Success(json.decodeFromJsonElement<T>(body))
    } catch (_: SerializationException) {
        bad()
    } catch (_: IllegalArgumentException) {
        bad()
    }

    private fun bad(): SourceResult.Failure = SourceResult.Failure(SourceError.BadPayload)

    private fun ListDetailsDto.asItem() = ItemDto(
        id = id, title = title, subtitle = subtitle, header_desc = header_desc,
        type = type, image = image, year = year, more_info = more_info,
    )

    /** `song.getDetails` returns either an object keyed by id or `{ "songs": [...] }`. */
    private fun findSong(body: JsonObject, rawId: String): ItemDto? {
        val element: JsonElement? = body[rawId]
            ?: (body["songs"] as? JsonArray)?.firstOrNull()
            ?: body.values.firstOrNull { it is JsonObject && (it["id"] as? JsonPrimitive)?.contentOrNull != null }
        return try {
            element?.let { json.decodeFromJsonElement(ItemDto.serializer(), it) }
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /**
     * `app.getLaunchData` is a flat object of rows with no titles, and the server returns its keys in a
     * different order from one call to the next. So the order and titles are fixed here
     * ([HOME_SECTIONS]); keys without an entry (channels, radio, shows, config) are dropped.
     */
    private fun launchSections(body: JsonObject): List<Section> = HOME_SECTIONS.mapNotNull { (key, title) ->
        val value = body[key] ?: return@mapNotNull null
        val items = try {
            json.decodeFromJsonElement(ListSerializer(ItemDto.serializer()), value)
        } catch (_: SerializationException) {
            return@mapNotNull null
        } catch (_: IllegalArgumentException) {
            return@mapNotNull null
        }.mapNotNull { it.toEntity() }
        if (items.isEmpty()) null else Section(title, items, key = key)
    }

    private companion object {
        const val PAGE_SIZE = "20"
        const val PLAYLIST_PAGE_SIZE = "100"

        /** Songs per page of an artist's full song list. */
        const val ARTIST_SONGS_PAGE = 50

        /** Items per page of a row's "See all" list. */
        const val MORE_PAGE_SIZE = 50

        /** Module calls in flight at once on one page. */
        const val MAX_PARALLEL_MODULES = 4

        /** Module sources for data the page already shows itself, or passes in as its own rows. */
        val PAGE_OWN_SOURCES = setOf("client", "list", "artists")

        /** The page's own rows: their module keys, and their titles when JioSaavn has no module for them. */
        const val ARTISTS_KEY = "artists"
        const val ARTISTS_ROW = "Artists"
        const val TOP_ALBUMS_KEY = "topAlbums"
        const val TOP_ALBUMS_ROW = "Top Albums"

        /** Songs per `webradio.getSong` call; the official app asks for 20. */
        const val RADIO_BATCH = 20

        /** 10 pages of 100: enough for any real playlist, and a hard stop if the API misbehaves. */
        const val MAX_PLAYLIST_PAGES = 10
        val HOME_SECTIONS = listOf(
            "new_trending" to "Trending now",
            "new_albums" to "New releases",
            "top_playlists" to "Top playlists",
            "charts" to "Charts",
        )
    }

    // --- Podcasts and Browse (Phase 6.2) ---

    /**
     * The Podcasts tab (`podcast.getAll`): its rows in the server's `position` order (the JSON key order happens to match
     * today, but [home] showed the server reorders keys between calls), with titles and subtitles. Every item is a show,
     * pictured by its square cover. An empty subtitle is null, so the UI picks its own fallback. "You Might Like" has
     * no `view_more` (and different shows on every call); the other rows page through [podcastMore].
     */
    suspend fun podcastHome(): SourceResult<List<Section>> =
        http.get("podcast.getAll").flatMap { body ->
            val rows = browseRows(body)
            if (rows.isEmpty()) bad() else SourceResult.Success(rows)
        }

    /**
     * One page (from 1) of a Podcasts row's full list, [PodcastPaging.PODCAST_MORE_PAGE] at a time. Its `view_more` call
     * (`podcast.getMoreData`) also needs the row's `source`, which [MoreLink] has no room for; it is the row's
     * [Section.key] (checked for every row on 2026-12-20). A row without "See all" is an empty list; as in [moreItems],
     * a failure past the first page is the end of the list.
     */
    suspend fun podcastMore(row: Section, page: Int): SourceResult<List<PodcastShow>> {
        val link = row.more ?: return SourceResult.Success(emptyList())
        val source = row.key ?: return SourceResult.Success(emptyList())
        val params = mapOf(
            "source" to source,
            link.pageParam to page.toString(),
            link.sizeParam to PodcastPaging.PODCAST_MORE_PAGE.toString(),
        )
        return when (val result = http.get(link.call, params)) {
            is SourceResult.Success -> SourceResult.Success(
                (result.value["data"] as? JsonArray).orEmpty().mapNotNull { browseEntity(it, json) as? PodcastShow },
            )
            is SourceResult.Failure -> {
                val endOfList = page > 1 && (result.error is SourceError.Api || result.error == SourceError.BadPayload)
                if (endOfList) SourceResult.Success(emptyList()) else result
            }
        }
    }

    /**
     * A show's page (`show.getHomePage`): details, seasons and the first [PodcastPaging.SHOW_EPISODES_PAGE] episodes
     * of [season], or of the latest season when it is null (what JioSaavn returns without `season_number`). Episodes
     * come newest first here, but [showEpisodes] pages oldest first: that is how the two calls answer. The follower
     * count, publisher and episode count rules are in [toShow]; JioSaavn's `language` for a show is not kept (it said
     * "english" for a Hindi show).
     */
    suspend fun show(showId: String, season: Int? = null): SourceResult<ShowDetails> {
        val params = buildMap {
            put("show_id", stripIdPrefix(showId))
            season?.let { put("season_number", it.toString()) }
            put("n", PodcastPaging.SHOW_EPISODES_PAGE.toString())
        }
        return http.get("show.getHomePage", params).flatMap { body ->
            decode<ShowPageDto>(body).flatMap { dto ->
                val details = dto.show_details ?: return@flatMap bad()
                val show = details.toShow()?.copy(seasons = dto.seasons.mapNotNull { it.toSeason() }.sortedBy { it.number })
                    ?: return@flatMap bad()
                SourceResult.Success(
                    ShowDetails(
                        show = show,
                        season = details.more_info?.season_number?.toIntOrNull() ?: season,
                        // JioSaavn can list an episode twice.
                        episodes = dto.episodes.mapNotNull { it.toEpisode(show) }.distinctBy { it.id },
                    ),
                )
            }
        }
    }

    /**
     * One page (from 1) of a season's episodes (`show.getAllEpisodes`), [PodcastPaging.SHOW_EPISODES_PAGE] at a time,
     * oldest first; [season] null means the latest. The answer is a bare JSON array; past the last page it is empty, which ends the
     * list.
     */
    suspend fun showEpisodes(showId: String, season: Int?, page: Int): SourceResult<List<PodcastEpisode>> {
        val params = buildMap {
            put("show_id", stripIdPrefix(showId))
            season?.let { put("season_number", it.toString()) }
            put("p", page.toString())
            put("n", PodcastPaging.SHOW_EPISODES_PAGE.toString())
        }
        return http.getElement("show.getAllEpisodes", params).flatMap { element ->
            val rows = element as? JsonArray ?: return@flatMap bad()
            SourceResult.Success(rows.mapNotNull { showItemOrNull(it)?.toEpisode() })
        }
    }

    /**
     * The Browse tiles: JioSaavn's channels (`browse_discover`), in its order. There is no call for just this list
     * (`channel.getAll`, `content.getBrowseDiscover` and the like are "not supported"), so it is read from
     * `app.getLaunchData` on the android host, the smallest answer that has it (about 170 KB; `content.getBrowseModules`
     * is 210 KB and the web `webapi.getLaunchData` 240 KB). Caller-tune channels are left out ([isCallerTuneChannel]).
     * Channels JioSaavn marks `available: 0` are kept: their pages still have songs and playlists.
     */
    suspend fun browse(): SourceResult<List<Channel>> =
        http.get("app.getLaunchData").flatMap { body ->
            val tiles = body["browse_discover"] as? JsonArray ?: return@flatMap bad()
            val channels = tiles.mapNotNull { tile ->
                val dto = try {
                    json.decodeFromJsonElement(ChannelDto.serializer(), tile)
                } catch (_: SerializationException) {
                    return@mapNotNull null
                } catch (_: IllegalArgumentException) {
                    return@mapNotNull null
                }
                if (dto.isCallerTuneChannel()) null else dto.toChannel()
            }.distinctBy { it.id }
            if (channels.isEmpty()) bad() else SourceResult.Success(channels)
        }

    /**
     * A channel's page (`channel.getDetails`), from the web host: the android host returns the same rows without their
     * `modules` (no titles, order or layout). Rows come in `position` order with their `scroll_type`; the editor's
     * note module (source `client`) becomes [ChannelPage.editorsNote]. A channel's `view_more` is always empty, so its
     * rows have no "See all". An unknown id answers `{"available":"0"}`, which is a [SourceError.BadPayload].
     */
    suspend fun channel(channelId: String): SourceResult<ChannelPage> =
        http.get("channel.getDetails", mapOf("channel_id" to stripIdPrefix(channelId)), web = true).flatMap { body ->
            decode<ChannelDto>(body).flatMap { dto ->
                val channel = dto.toChannel() ?: return@flatMap bad()
                SourceResult.Success(
                    ChannelPage(
                        channel = channel,
                        description = cleanDescription(dto.header_desc),
                        editorsNote = cleanDescription(dto.more_info?.editors_note?.message),
                        followerCount = dto.more_info?.follower_count?.toLongOrNull(),
                        rows = browseRows(body),
                    ),
                )
            }
        }

    /**
     * Rows from a podcast or channel response's `modules`, in `position` order. Unlike [moduleSections], every row's
     * `source` is a key of the same response, so nothing more is fetched. Rows with no title (the editor's note) or no
     * items the app can show are left out.
     */
    private fun browseRows(body: JsonObject): List<Section> =
        (body["modules"] as? JsonObject)?.entries.orEmpty()
            .mapNotNull { (key, value) -> (value as? JsonObject)?.let { key to it } }
            .sortedBy { (_, module) -> module.text("position")?.toIntOrNull() ?: Int.MAX_VALUE }
            .mapNotNull { (key, module) ->
                val title = module.text("title").clean() ?: return@mapNotNull null
                val items = (body[module.text("source") ?: key] as? JsonArray).orEmpty().mapNotNull { browseEntity(it, json) }
                if (items.isEmpty()) return@mapNotNull null
                Section(
                    title, items, key = key, more = moreLink(module),
                    subtitle = module.text("subtitle").clean(),
                    scrollType = module.text("scroll_type")?.takeIf { it.isNotBlank() },
                )
            }

    private fun showItemOrNull(element: JsonElement): ShowItemDto? = try {
        json.decodeFromJsonElement(ShowItemDto.serializer(), element)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    internal object PodcastPaging {
        /** Episodes per show page and per `show.getAllEpisodes` page. */
        const val SHOW_EPISODES_PAGE = 20

        /** Shows per page of a Podcasts row's "See all". */
        const val PODCAST_MORE_PAGE = 50
    }
}
