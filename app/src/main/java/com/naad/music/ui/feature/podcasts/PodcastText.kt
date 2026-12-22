package com.naad.music.ui.feature.podcasts

import com.naad.music.ui.common.formatDate
import com.naad.music.ui.common.totalLengthText

/*
 * Text and paging rules for the Podcasts tab and the Show page. Pure functions, unit tested.
 */

/**
 * The line under a show's followers: `Podcast · 2 seasons · 15 episodes`. Seasons are named only when there is more
 * than one; [episodeCount] is the shown season's (JioSaavn counts per season), left out when unknown.
 */
fun showMetaLine(seasonCount: Int, episodeCount: Int?): String = buildList {
    add("Podcast")
    if (seasonCount > 1) add("$seasonCount seasons")
    if (episodeCount != null && episodeCount > 0) add(if (episodeCount == 1) "1 episode" else "$episodeCount episodes")
}.joinToString(" · ")

/** An episode row's second line: `30 Sep 2025 · 12 min`, with whichever parts are known. */
fun episodeMetaLine(releaseDate: String?, durationSec: Int): String =
    listOfNotNull(releaseDate?.takeIf { it.isNotBlank() }?.let(::formatDate), totalLengthText(durationSec)).joinToString(" · ")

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
