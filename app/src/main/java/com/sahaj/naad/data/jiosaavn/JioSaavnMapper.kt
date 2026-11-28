package com.sahaj.naad.data.jiosaavn

import com.sahaj.naad.data.jiosaavn.dto.ArtistMapDto
import com.sahaj.naad.data.jiosaavn.dto.ItemDto
import com.sahaj.naad.model.Album
import com.sahaj.naad.model.Artist
import com.sahaj.naad.model.MediaEntity
import com.sahaj.naad.model.Playlist
import com.sahaj.naad.model.Track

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
private fun String?.toImageUrl(): String? =
    this?.takeIf { it.isNotBlank() }?.replaceFirst("http://", "https://")

private fun String?.clean(): String? = this?.let(::decodeHtmlEntities)?.trim()?.takeIf { it.isNotEmpty() }

private fun ArtistMapDto?.primaryNames(): String? =
    this?.primary_artists?.mapNotNull { it.name.clean() }?.distinct()?.joinToString(", ")?.takeIf { it.isNotEmpty() }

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
    )
}

fun ItemDto.toArtist(): Artist? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val name = (name ?: title).clean() ?: return null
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
    )
}

/** Maps by `type`; types the app has no screen for (channels, radio stations, shows) become null. */
fun ItemDto.toEntity(): MediaEntity? = when (type) {
    "song" -> toTrack()
    "album" -> toAlbum()
    "artist" -> toArtist()
    "playlist" -> toPlaylist()
    else -> null
}

/** Collapses the runs of spaces JioSaavn pads descriptions with. */
fun cleanDescription(text: String?): String? = text?.let(::decodeHtmlEntities)
    ?.lines()
    ?.joinToString("\n") { it.replace(Regex("[ \t]+"), " ").trim() }
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
