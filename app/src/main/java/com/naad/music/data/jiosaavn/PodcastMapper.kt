package com.naad.music.data.jiosaavn

import com.naad.music.data.jiosaavn.dto.ChannelDto
import com.naad.music.data.jiosaavn.dto.ItemDto
import com.naad.music.data.jiosaavn.dto.ShowItemDto
import com.naad.music.model.Channel
import com.naad.music.model.MediaEntity
import com.naad.music.model.PodcastEpisode
import com.naad.music.model.PodcastSeason
import com.naad.music.model.PodcastShow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Podcast and Browse DTO -> domain mapping. Pure functions, like JioSaavnMapper. */

/** The label JioSaavn gives shows it has no publisher for (also in `partner_name`). */
private const val PLACEHOLDER_PUBLISHER = "Podcaster"

/**
 * A show card or a show's details. The square cover is `more_info.square_image`: the top-level `image` of a show is a
 * wide banner (`-BG.jpg`), kept as [PodcastShow.bannerUrl].
 *
 * Followers come from `followers_count`. Show details also carry `fan_count`, a few dozen off in either direction
 * (6854 vs 6870, 19420 vs 19390); `followers_count` is the one named like the `follower_count` of playlists and
 * channels, so counts read the same everywhere. `fan_count` is used only when it is missing.
 */
fun ShowItemDto.toShow(): PodcastShow? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    val info = more_info
    return PodcastShow(
        id = prefixId(rawId),
        title = title,
        subtitle = subtitle.clean(),
        imageUrl = (info?.square_image?.takeIf { it.isNotBlank() } ?: image).toImageUrl(),
        // Without a square cover, `image` is the only picture and already used above.
        bannerUrl = if (info?.square_image.isNullOrBlank()) null else image.toImageUrl(),
        description = cleanDescription(info?.description ?: header_desc),
        publisher = publisher(info?.label, info?.partner_name),
        followerCount = (info?.followers_count ?: info?.fan_count)?.toLongOrNull(),
        episodeCount = info?.total_episodes?.toIntOrNull(),
    )
}

/** A real label, or null for none or the placeholder "Podcaster" (the real name, if any, is then only in the title). */
private fun publisher(label: String?, partner: String?): String? =
    listOf(label, partner).firstNotNullOfOrNull { name ->
        name.clean()?.takeUnless { it.equals(PLACEHOLDER_PUBLISHER, ignoreCase = true) }
    }

fun ShowItemDto.toSeason(): PodcastSeason? {
    val number = more_info?.season_number?.toIntOrNull() ?: return null
    return PodcastSeason(
        number = number,
        title = title.clean() ?: "Season $number",
        episodeCount = more_info.numEpisodes?.toIntOrNull(),
    )
}

/**
 * An episode row. [show] fills in the show's id and title when the row lacks them. `episode_number`, the description
 * and `header_desc` ("Episode from …") are not read: see [PodcastEpisode].
 */
fun ShowItemDto.toEpisode(show: PodcastShow? = null): PodcastEpisode? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    val info = more_info
    val showId = info?.show_id?.takeIf { it.isNotBlank() }?.let(::prefixId) ?: show?.id ?: return null
    return PodcastEpisode(
        id = prefixId(rawId),
        title = title,
        showId = showId,
        showTitle = info?.show_title.clean() ?: show?.title ?: "",
        seasonNumber = info?.season_no?.toIntOrNull(),
        releaseDate = info?.release_date?.takeIf { it.isNotBlank() },
        durationSec = info?.duration?.toIntOrNull() ?: 0,
        imageUrl = (image?.takeIf { it.isNotBlank() } ?: info?.square_image).toImageUrl(),
        playCount = play_count?.toLongOrNull()?.takeIf { it > 0 },
        explicit = explicit_content == "1",
    )
}

fun ChannelDto.toChannel(): Channel? {
    val rawId = id?.takeIf { it.isNotBlank() } ?: return null
    val title = title.clean() ?: return null
    return Channel(
        id = prefixId(rawId),
        title = title,
        imageUrl = image.toImageUrl(),
        badge = more_info?.badge.clean(),
        kind = more_info?.sub_type.clean(),
        shareUrl = perma_url?.takeIf { it.startsWith("https://") },
    )
}

/**
 * JioSaavn's "Top JioTunes" channel: songs to set as a Jio caller tune, which the app can't do (it needs a Jio number
 * and a login). Recognised by "JioTunes" in its title or its tags (`{"situation": ["JioTunes"]}`), not by id, so a
 * renamed or second JioTunes channel is caught too.
 */
fun ChannelDto.isCallerTuneChannel(): Boolean {
    val tagged = more_info?.tags?.let { tags ->
        (tags as? JsonObject)?.values.orEmpty().any { values ->
            (values as? JsonArray).orEmpty().any { (it as? JsonPrimitive)?.contentOrNull?.contains(JIOTUNES, true) == true }
        }
    } == true
    return tagged || title?.contains(JIOTUNES, ignoreCase = true) == true
}

private const val JIOTUNES = "JioTunes"

/**
 * One item of a podcast or channel row. Shows become [PodcastShow]; everything else goes through [toEntity], so songs,
 * albums, playlists and radio stations map as they do on every other page, and what the app can't show is null.
 */
fun browseEntity(element: JsonElement, json: Json): MediaEntity? {
    val type = ((element as? JsonObject)?.get("type") as? JsonPrimitive)?.contentOrNull ?: return null
    return try {
        if (type == "show") {
            json.decodeFromJsonElement(ShowItemDto.serializer(), element).toShow()
        } else {
            json.decodeFromJsonElement(ItemDto.serializer(), element).toEntity()
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
