package com.naad.music.ui.feature.library

import com.naad.music.data.library.SavedItem
import com.naad.music.data.library.SavedKind
import com.naad.music.data.library.UserPlaylist
import com.naad.music.ui.designsystem.songCountText

/** My Library's filter chips, with JioSaavn's names. One at a time; none selected shows everything. */
enum class LibraryFilter(val label: String) {
    Playlists("Playlists"),
    Albums("Albums"),
    Artists("Artists"),
    Podcasts("Podcasts"),
}

/** One row of My Library below the built-in rows: one of the user's playlists, or something saved from JioSaavn. */
sealed interface LibraryEntry {
    val title: String

    data class Own(val playlist: UserPlaylist) : LibraryEntry {
        override val title: String get() = playlist.name
    }

    data class Saved(val item: SavedItem) : LibraryEntry {
        override val title: String get() = item.title
    }
}

/** The rows My Library always offers, above the user's own items. */
enum class BuiltInRow(val title: String) {
    LikedSongs("Liked Songs"),
    RecentlyPlayed("Recently Played"),
    NewPlaylist("New Playlist"),
}

/**
 * The user's playlists (most recently changed first), then what they saved (newest first), narrowed by the selected
 * [filter] and by the search [query] (a case-insensitive match on the title). Playlists covers both the user's own
 * playlists and saved JioSaavn playlists.
 */
fun libraryEntries(
    playlists: List<UserPlaylist>,
    saved: List<SavedItem>,
    filter: LibraryFilter?,
    query: String,
): List<LibraryEntry> {
    val own = if (filter == null || filter == LibraryFilter.Playlists) playlists.map { LibraryEntry.Own(it) } else emptyList()
    val kept = saved.filter { filter == null || it.kind.filter == filter }.map { LibraryEntry.Saved(it) }
    return (own + kept).filter { it.title.matches(query) }
}

/**
 * The built-in rows to show: none while a filter is selected; Recently Played only once something has been played;
 * while searching, the ones whose title matches (New Playlist isn't something to find, so it hides).
 */
fun builtInRows(filter: LibraryFilter?, query: String, hasRecentlyPlayed: Boolean): List<BuiltInRow> {
    if (filter != null) return emptyList()
    return BuiltInRow.entries.filter { row ->
        when (row) {
            BuiltInRow.RecentlyPlayed -> hasRecentlyPlayed && row.title.matches(query)
            BuiltInRow.NewPlaylist -> query.isBlank()
            BuiltInRow.LikedSongs -> row.title.matches(query)
        }
    }
}

private fun String.matches(query: String): Boolean = query.isBlank() || contains(query.trim(), ignoreCase = true)

private val SavedKind.filter: LibraryFilter
    get() = when (this) {
        SavedKind.Album -> LibraryFilter.Albums
        SavedKind.Playlist -> LibraryFilter.Playlists
        SavedKind.Artist -> LibraryFilter.Artists
        SavedKind.Show -> LibraryFilter.Podcasts
    }

/** The line under a saved item's title, per the design: "Album · <artists>", "Playlist · JioSaavn", "Artist", "Podcast". */
fun SavedItem.subtitleText(): String = when (kind) {
    SavedKind.Album -> subtitle?.takeIf { it.isNotBlank() }?.let { "Album · $it" } ?: "Album"
    SavedKind.Playlist -> "Playlist · JioSaavn"
    SavedKind.Artist -> "Artist"
    SavedKind.Show -> "Podcast"
}

/** "Playlist · 18 songs". */
fun playlistSubtitle(songCount: Int): String = "Playlist · ${songCountText(songCount)}"

/**
 * A list's total length for a page header: "34 min", "4 hr 10 min", "1 hr" (the design's form). Null when no song
 * has a length, so the header doesn't claim "0 min".
 */
fun totalLengthText(totalSec: Int): String? {
    if (totalSec <= 0) return null
    val minutes = (totalSec + 30) / 60
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "${minutes.coerceAtLeast(1)} min"
        rest == 0 -> "$hours hr"
        else -> "$hours hr $rest min"
    }
}
