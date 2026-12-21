@file:Suppress("PropertyName")

package com.naad.music.data.jiosaavn.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Wire DTOs for podcasts (`podcast.getAll`, `show.getHomePage`, `show.getAllEpisodes`) and Browse channels
 * (`browse_discover`, `channel.getDetails`). Same rules as Dtos.kt: every field nullable with a default, numbers as
 * String? (some arrive as JSON numbers, e.g. a card's `season_number`; the lenient JioSaavnJson reads those as text).
 */

/** A show, a season or an episode: they share one shape and differ in `type` and in which `more_info` keys are set. */
@Serializable
data class ShowItemDto(
    val id: String? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val header_desc: String? = null,
    val type: String? = null,
    /** Shows: the wide banner (`-BG.jpg`). Episodes: the episode's own square image. */
    val image: String? = null,
    val perma_url: String? = null,
    val language: String? = null,
    val year: String? = null,
    val play_count: String? = null,
    val explicit_content: String? = null,
    val more_info: ShowMoreInfoDto? = null,
)

@Serializable
data class ShowMoreInfoDto(
    /** Shows: the square cover. */
    val square_image: String? = null,
    val description: String? = null,
    /** Show cards and details: the season they point at. Seasons: their number. */
    val season_number: String? = null,
    /** The publisher, or the placeholder "Podcaster"; `partner_name` is the same or the same placeholder. */
    val label: String? = null,
    val partner_name: String? = null,
    val followers_count: String? = null,
    val fan_count: String? = null,
    /** Show details: episodes in the season returned (per season, not per show). */
    val total_episodes: String? = null,
    /** Seasons: their episode count. */
    val numEpisodes: String? = null,
    val release_date: String? = null,
    // Episodes:
    val duration: String? = null,
    val show_id: String? = null,
    val show_title: String? = null,
    val season_no: String? = null,
    val encrypted_media_url: String? = null,
)

/** `show.getHomePage`: the show, its seasons and the first episodes of one season. */
@Serializable
data class ShowPageDto(
    val show_details: ShowItemDto? = null,
    val seasons: List<ShowItemDto> = emptyList(),
    val episodes: List<ShowItemDto> = emptyList(),
)

/** A `browse_discover` tile, and the header of a `channel.getDetails` answer (whose rows are read separately). */
@Serializable
data class ChannelDto(
    val id: String? = null,
    val title: String? = null,
    val header_desc: String? = null,
    val type: String? = null,
    val image: String? = null,
    val perma_url: String? = null,
    val more_info: ChannelMoreInfoDto? = null,
)

@Serializable
data class ChannelMoreInfoDto(
    val badge: String? = null,
    val sub_type: String? = null,
    val available: String? = null,
    val follower_count: String? = null,
    val editors_note: EditorsNoteDto? = null,
    /** `{"situation": ["JioTunes"]}`, `{"mood": [...]}`, or `[]` when there are none. */
    val tags: JsonElement? = null,
)

@Serializable
data class EditorsNoteDto(val title: String? = null, val message: String? = null)
