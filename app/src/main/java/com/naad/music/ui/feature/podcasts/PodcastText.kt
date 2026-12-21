package com.naad.music.ui.feature.podcasts

import java.util.Locale

/*
 * Text and paging rules for the Podcasts tab and the Show page. Pure functions, unit tested.
 * "Follower" / "Followers" / "Episodes" are JioSaavn's own words.
 */

/** `6854` -> `6.9K Followers`, `1` -> `1 Follower`, `250` -> `250 Followers`. */
fun followersText(count: Long): String = if (count == 1L) "1 Follower" else "${compactCount(count)} Followers"

/** `1234` -> `1.2K`, `19420` -> `19K`, `2500000` -> `2.5M`. */
internal fun compactCount(count: Long): String {
    fun short(value: Double, unit: String) =
        (if (value < 10) "%.1f".format(Locale.ROOT, value).removeSuffix(".0") else "%.0f".format(Locale.ROOT, value)) + unit
    return when {
        count >= 1_000_000_000 -> short(count / 1e9, "B")
        count >= 1_000_000 -> short(count / 1e6, "M")
        count >= 1_000 -> short(count / 1e3, "K")
        else -> count.toString()
    }
}

/**
 * The line under a show's followers: `Podcast · 2 seasons · 15 episodes`. Seasons are named only when there is more
 * than one; [episodeCount] is the shown season's (JioSaavn counts per season), left out when unknown.
 */
fun showMetaLine(seasonCount: Int, episodeCount: Int?): String = buildList {
    add("Podcast")
    if (seasonCount > 1) add("$seasonCount seasons")
    if (episodeCount != null && episodeCount > 0) add(if (episodeCount == 1) "1 episode" else "$episodeCount episodes")
}.joinToString(" · ")

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** `2025-09-30` -> `30 Sep 2025`; anything else as it came; blank -> null. */
internal fun episodeDate(date: String?): String? {
    val text = date?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val parts = text.split('-')
    val day = parts.getOrNull(2)?.toIntOrNull()
    val month = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }
    return if (parts.size == 3 && day != null && month != null) "$day ${MONTHS[month - 1]} ${parts[0]}" else text
}

/** `690` -> `12 min` (rounded, at least 1), `3900` -> `1 hr 5 min`, `3600` -> `1 hr`; 0 or less -> null. */
internal fun episodeLength(durationSec: Int): String? {
    if (durationSec <= 0) return null
    val minutes = ((durationSec + 30) / 60).coerceAtLeast(1)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$minutes min"
        rest == 0 -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}

/** An episode row's second line: `30 Sep 2025 · 12 min`, with whichever parts are known. */
fun episodeMetaLine(releaseDate: String?, durationSec: Int): String =
    listOfNotNull(episodeDate(releaseDate), episodeLength(durationSec)).joinToString(" · ")

/**
 * Which `showEpisodes` page to load next to continue a season's list newest first. `show` gives the newest episodes
 * first, but `showEpisodes` pages oldest first, so the episodes not loaded yet are the first `total - loaded` of the
 * oldest-first list, and the newest of them is on the page returned here. Null when everything is loaded (or the total
 * is unknown). The caller reverses that page and drops episodes it already has.
 */
fun olderEpisodesPage(total: Int?, loaded: Int, pageSize: Int): Int? {
    if (total == null || pageSize <= 0) return null
    val remaining = total - loaded
    if (remaining <= 0) return null
    return (remaining - 1) / pageSize + 1
}
