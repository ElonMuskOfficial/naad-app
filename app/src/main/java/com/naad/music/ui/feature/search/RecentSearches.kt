package com.naad.music.ui.feature.search

import com.naad.music.data.library.Library
import kotlinx.coroutines.flow.Flow

/**
 * Recent Searches as Search uses them. [Library] keeps them on the phone; this narrow view of it lets the view model be
 * tested without a database.
 */
interface SearchHistory {
    /** Newest first. */
    val searches: Flow<List<String>>
    suspend fun record(query: String)
    suspend fun remove(query: String)
    suspend fun clear()
}

fun Library.asSearchHistory(): SearchHistory = object : SearchHistory {
    override val searches: Flow<List<String>> = recentSearches
    override suspend fun record(query: String) = recordSearch(query)
    override suspend fun remove(query: String) = removeSearch(query)
    override suspend fun clear() = clearRecentSearches()
}

/**
 * How a search goes into Recent Searches: what to record, and which older entries it replaces.
 * - The query is trimmed and runs of spaces become one ("arijit   singh " is "arijit singh"); a blank query is not
 *   recorded ([query] is null).
 * - The same search in other letter case is one search: the older spelling is removed ([replaced]) and the new one goes
 *   to the top, as typed. Recording the very same text again just moves it to the top (the library does that).
 */
data class RecentSearchUpdate(val query: String?, val replaced: List<String>)

fun recentSearchUpdate(existing: List<String>, query: String): RecentSearchUpdate {
    val clean = query.trim().replace(WHITESPACE, " ")
    if (clean.isEmpty()) return RecentSearchUpdate(null, emptyList())
    return RecentSearchUpdate(clean, existing.filter { it != clean && it.equals(clean, ignoreCase = true) })
}

private val WHITESPACE = Regex("""\s+""")
