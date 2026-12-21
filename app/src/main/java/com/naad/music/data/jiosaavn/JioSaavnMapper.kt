package com.naad.music.data.jiosaavn

import com.naad.music.data.jiosaavn.dto.ArtistMapDto
import com.naad.music.data.jiosaavn.dto.ItemDto
import com.naad.music.model.Album
import com.naad.music.model.Artist
import com.naad.music.model.ArtistRef
import com.naad.music.model.MediaEntity
import com.naad.music.model.Playlist
import com.naad.music.model.RadioStation
import com.naad.music.model.SearchGroup
import com.naad.music.model.SearchGroupKind
import com.naad.music.model.TopResults
import com.naad.music.model.SongDetails
import com.naad.music.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** DTO -> domain mapping. Pure functions; nothing here touches the network or Android. */

const val ID_PREFIX = "saavn:"

fun prefixId(rawId: String): String = ID_PREFIX + rawId

fun stripIdPrefix(id: String): String = id.removePrefix(ID_PREFIX)

private val ENTITY = Regex("""&(?:#(\d+)|#[xX]([0-9a-fA-F]+)|(quot|amp|lt|gt|apos|nbsp));""")

/** Single-pass HTML entity decode: `&amp;quot;` becomes `&quot;`, not `"`. */
fun decodeHtmlEntities(text: String): String {
    if ('&' !in text) return text
    return ENTITY.replace(text) { m ->
        val (dec, hex, name) = m.destructured
        when {
            name.isNotEmpty() -> when (name) {
                "quot" -> "\""
                "amp" -> "&"
                "lt" -> "<"
                "gt" -> ">"
                "apos" -> "'"
                else -> " "
            }
            else -> {
                val cp = if (dec.isNotEmpty()) dec.toIntOrNull() else hex.toIntOrNull(16)
                if (cp != null && Character.isValidCodePoint(cp)) String(Character.toChars(cp)) else m.value
            }
        }
    }
}

/** JioSaavn sometimes returns `http://` image links, which Android blocks as cleartext. */
internal fun String?.toImageUrl(): String? =
    this?.takeIf { it.isNotBlank() }?.replaceFirst("http://", "https://")

internal fun String?.clean(): String? = this?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() }

/**
 * JioSaavn joins several artists in one name with `|` ("Imagine Dragons|Kendrick Lamar"); this shows them the way the rest
 * of the app lists artists, "Imagine Dragons, Kendrick Lamar". Only for artist names: titles keep a `|` they use on purpose.
 */
fun artistName(name: String): String =
    name.split('|').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")

private fun ArtistMapDto?.primaryNames(): String? =
    this?.primary_artists?.mapNotNull { it.name.clean()?.let(::artistName) }?.distinct()?.joinToString(", ")?.takeIf { it.isNotEmpty() }

/** The main artists with their ids, in the API's order, each once. */
private fun ArtistMapDto?.primaryRefs(): List<ArtistRef> =
    this?.primary_artists.orEmpty().mapNotNull { ref ->
        val id = ref.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val name = ref.name.clean()?.let(::artistName)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        ArtistRef(prefixId(id), name)
    }.distinctBy { it.id }

private fun ItemDto.artistsText(): String =
    more_info?.artistMap.primaryNames() ?: more_info?.music.clean() ?: subtitle.clean() ?: ""

fun ItemDto.toTrack(): Track? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    return Track(
        id = prefixId(rawId),
        title = title,
        artists = artistsText(),
        album = more_info?.album.clean(),
        albumId = more_info?.album_id?.takeIf { it.isNotBlank() }?.let(::prefixId),
        durationSec = more_info?.duration?.toIntOrNull() ?: 0,
        imageUrl = image.toImageUrl(),
        artistRefs = more_info?.artistMap.primaryRefs(),
        explicit = explicit_content == "1",
        playCount = play_count?.toLongOrNull()?.takeIf { it > 0 },
        label = more_info?.label.clean(),
        releaseDate = more_info?.release_date?.takeIf { it.isNotBlank() } ?: year?.takeIf { it.isNotBlank() },
        composer = more_info?.music.clean(),
        hasLyrics = when (more_info?.has_lyrics) {
            "true" -> true
            "false" -> false
            else -> null
        },
    )
}

/**
 * A song with its credits, for the Song Details sheet. The credits are `more_info.artistMap.artists` grouped by `role`
 * (`music`, `lyricist`, `singer`, `starring`), in the API's order, each name once; Music falls back to `more_info.music`.
 */
fun ItemDto.toSongDetails(): SongDetails? {
    val track = toTrack() ?: return null
    val credits = more_info?.artistMap?.artists.orEmpty()
    fun role(vararg names: String): List<String> =
        credits.filter { it.role in names }.mapNotNull { it.name.clean()?.let(::artistName) }.filter { it.isNotEmpty() }.distinct()
    return SongDetails(
        track = track,
        language = language?.takeIf { it.isNotBlank() },
        music = role("music").ifEmpty { listOfNotNull(track.composer) },
        lyricists = role("lyricist"),
        singers = role("singer", "singers"),
        starring = role("starring"),
        copyright = copyrightText(more_info?.copyright_text),
        shareUrl = perma_url?.takeIf { it.startsWith("https://") },
    )
}

fun ItemDto.toAlbum(): Album? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    return Album(
        id = prefixId(rawId),
        title = title,
        artists = artistsText(),
        year = year?.takeIf { it.isNotBlank() },
        imageUrl = image.toImageUrl(),
        subtitle = subtitle.clean(),
        songCount = more_info?.song_count?.toIntOrNull(),
    )
}

fun ItemDto.toArtist(): Artist? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val name = (name ?: title).clean()?.let(::artistName)?.takeIf { it.isNotEmpty() } ?: return null
    return Artist(id = prefixId(rawId), name = name, imageUrl = image.toImageUrl())
}

fun ItemDto.toPlaylist(): Playlist? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    return Playlist(
        id = prefixId(rawId),
        title = title,
        songCount = more_info?.song_count?.toIntOrNull(),
        imageUrl = image.toImageUrl(),
        subtitle = subtitle.clean(),
    )
}

/**
 * A `radio_station` row. Featured stations have the station's name as their id; artist stations have the artist's id,
 * with the artist's name in `more_info.query`. Other station types become null.
 */
fun ItemDto.toRadioStation(): RadioStation? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    val (kind, name) = when (more_info?.featured_station_type) {
        "featured" -> RadioStation.Kind.Featured to rawId
        "artist" -> RadioStation.Kind.Artist to (more_info.query.clean() ?: title)
        else -> return null
    }
    return RadioStation(
        id = prefixId(rawId),
        title = title,
        subtitle = subtitle.clean(),
        imageUrl = image.toImageUrl(),
        kind = kind,
        name = name,
        language = more_info.language?.takeIf { it.isNotBlank() },
    )
}

/**
 * The main artists of [songs] as artists to open, each once, in song order (the first song's first): the album and
 * playlist pages' "Artists" row. A "Various Artists" album credits each song's own artists, so this is who is on it.
 */
fun songArtists(songs: List<ItemDto>): List<Artist> =
    songs.flatMap { it.more_info?.artistMap?.primary_artists.orEmpty() }
        .mapNotNull { ref -> ItemDto(id = ref.id, name = ref.name, image = ref.image).toArtist() }
        .distinctBy { it.id }

/** JioSaavn writes the copyright and phonogram marks as "(C)" and "(P)"; this shows the real signs. */
fun copyrightText(text: String?): String? =
    text.clean()?.replace("(C)", "\u00A9")?.replace("(c)", "\u00A9")?.replace("(P)", "\u2117")?.replace("(p)", "\u2117")

/** A playlist's owner as JioSaavn shows it: `firstname` and `lastname` ("JioSaavn" for its editorial playlists). */
fun ownerName(firstname: String?, lastname: String?): String? =
    listOfNotNull(firstname.clean(), lastname.clean()).joinToString(" ").takeIf { it.isNotEmpty() }

/** Maps by `type`; types the app can't show (channels, shows, episodes) become null. */
fun ItemDto.toEntity(): MediaEntity? = when (type) {
    "song" -> toTrack()
    "album" -> toAlbum()
    "artist" -> toArtist()
    "playlist" -> toPlaylist()
    "radio_station" -> toRadioStation()
    else -> null
}

/** The last path segment of a JioSaavn page link, which `webapi.get` takes as `token`. */
fun pageToken(url: String?): String? =
    url?.trimEnd('/')?.substringAfterLast('/')?.substringBefore('?')?.takeIf { it.isNotBlank() }

/** Collapses the runs of spaces JioSaavn pads descriptions with. */
fun cleanDescription(text: String?): String? = text?.let(::decodeHtmlEntities)
    ?.lines()
    ?.joinToString("\n") { it.replace(Regex("[ \t]+"), " ").trim() }
    ?.trim()
    ?.takeIf { it.isNotEmpty() }

/**
 * `autocomplete.get` answers with a group per kind (`songs`, `albums`, `artists`, `playlists`, `shows`, plus `topquery`
 * and `episodes`), each with a `position` and a `data` array. This keeps JioSaavn's top result and the groups the app
 * can show, in `position` order (it changes with the query: playlists come first for "arijit", artists for "tum").
 * The top result is taken out of its group, an item listed twice in a group is kept once, and empty groups are left
 * out. Autocomplete songs carry their artists only as text (`more_info.primary_artists`), with no ids or duration.
 */
fun topResults(body: JsonObject, json: Json): TopResults {
    fun items(key: String): List<MediaEntity> =
        ((body[key] as? JsonObject)?.get("data") as? JsonArray).orEmpty().mapNotNull { autocompleteEntity(it, json) }
    val top = items("topquery").firstOrNull()
    val groups = AUTOCOMPLETE_GROUPS
        .mapNotNull { (key, kind) ->
            val group = body[key] as? JsonObject ?: return@mapNotNull null
            val position = (group["position"] as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: Int.MAX_VALUE
            val entities = items(key).filter { it.id != top?.id }.distinctBy { it.id }
            if (entities.isEmpty()) null else position to SearchGroup(kind, entities)
        }
        .sortedBy { it.first }
        .map { it.second }
    return TopResults(top, groups)
}

private val AUTOCOMPLETE_GROUPS = listOf(
    "songs" to SearchGroupKind.Songs,
    "albums" to SearchGroupKind.Albums,
    "artists" to SearchGroupKind.Artists,
    "playlists" to SearchGroupKind.Playlists,
    "shows" to SearchGroupKind.Podcasts,
)

private fun autocompleteEntity(element: JsonElement, json: Json): MediaEntity? {
    val entity = browseEntity(element, json)
    if (entity !is Track || entity.artists.isNotEmpty()) return entity
    val artists = ((element as? JsonObject)?.get("more_info") as? JsonObject)?.text("primary_artists").clean()
    return if (artists == null) entity else entity.copy(artists = artistName(artists))
}

private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
