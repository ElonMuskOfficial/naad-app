@file:Suppress("PropertyName")

package com.naad.music.data.jiosaavn.dto

import kotlinx.serialization.Serializable

/*
 * Wire DTOs for JioSaavn. Rules: every field nullable with a default; numbers and booleans are
 * declared String? (they arrive as "123" / "true" / "1") and converted in JioSaavnMapper.
 * Property names match the JSON keys. DTOs never leave data/jiosaavn.
 */

/** Any song / album / playlist / artist row, as it appears in search results, sections and lists. */
@Serializable
data class ItemDto(
    val id: String? = null,
    val title: String? = null,
    /** Artist rows use `name` instead of `title`. */
    val name: String? = null,
    val subtitle: String? = null,
    val header_desc: String? = null,
    val type: String? = null,
    val image: String? = null,
    val perma_url: String? = null,
    val year: String? = null,
    val language: String? = null,
    val play_count: String? = null,
    val explicit_content: String? = null,
    val more_info: MoreInfoDto? = null,
)

@Serializable
data class MoreInfoDto(
    val album: String? = null,
    val album_id: String? = null,
    val album_url: String? = null,
    val duration: String? = null,
    val label: String? = null,
    val has_lyrics: String? = null,
    val release_date: String? = null,
    val copyright_text: String? = null,
    val encrypted_media_url: String? = null,
    /** Display string of the music director / main artists; fallback when `artistMap` is missing. */
    val music: String? = null,
    val song_count: String? = null,
    val follower_count: String? = null,
    /** A playlist's owner: `firstname` "JioSaavn" for editorial playlists, plus `lastname` for a user's. */
    val firstname: String? = null,
    val lastname: String? = null,
    val artistMap: ArtistMapDto? = null,
    /** Radio station rows: `featured` or `artist`, the artist's name for an artist station, and the language. */
    val featured_station_type: String? = null,
    val query: String? = null,
    val language: String? = null,
)

@Serializable
data class ArtistMapDto(
    val primary_artists: List<ArtistRefDto> = emptyList(),
    val featured_artists: List<ArtistRefDto> = emptyList(),
    val artists: List<ArtistRefDto> = emptyList(),
)

@Serializable
data class ArtistRefDto(
    val id: String? = null,
    val name: String? = null,
    val role: String? = null,
    val image: String? = null,
)

/** `search.getResults` and `search.getMoreResults`. */
@Serializable
data class SearchResponseDto(
    val total: String? = null,
    val start: String? = null,
    val results: List<ItemDto> = emptyList(),
)

/** `content.getAlbumDetails` and `playlist.getDetails`: header fields plus `list`. */
@Serializable
data class ListDetailsDto(
    val id: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val header_desc: String? = null,
    val type: String? = null,
    val image: String? = null,
    val year: String? = null,
    val language: String? = null,
    val perma_url: String? = null,
    val list_count: String? = null,
    val more_info: MoreInfoDto? = null,
    val list: List<ItemDto> = emptyList(),
)

/** `artist.getArtistPageDetails`. */
@Serializable
data class ArtistPageDto(
    val artistId: String? = null,
    val name: String? = null,
    val subtitle: String? = null,
    val image: String? = null,
    val follower_count: String? = null,
    /** A JSON boolean; the lenient decoder reads it as "true" / "false". */
    val isVerified: String? = null,
    val dominantLanguage: String? = null,
    /** Whether JioSaavn has an artist station for this artist (a JSON boolean, read as text). */
    val isRadioPresent: String? = null,
    val topSongs: TopSongsDto? = null,
    val topAlbums: TopAlbumsDto? = null,
    /** Page links; their last path segment is the artist's token for `webapi.get`. */
    val urls: ArtistUrlsDto? = null,
)

@Serializable
data class ArtistUrlsDto(val songs: String? = null, val albums: String? = null)

@Serializable
data class TopSongsDto(val songs: List<ItemDto> = emptyList(), val total: String? = null)

@Serializable
data class TopAlbumsDto(val albums: List<ItemDto> = emptyList(), val total: String? = null)
