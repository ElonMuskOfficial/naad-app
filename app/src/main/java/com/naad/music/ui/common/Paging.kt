package com.naad.music.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/** The result of adding a page to a list loaded so far. */
data class Appended<T>(val items: List<T>, val complete: Boolean)

/**
 * Joins a newly loaded [page] onto [loaded], dropping items already there. The list is [Appended.complete] once it has
 * [total] items or a page adds nothing new: JioSaavn can repeat a page or keep answering past the end (the song search
 * returns songs for any page number), so the end can't be left to an empty page alone.
 */
fun <T> appendPage(loaded: List<T>, page: List<T>, total: Int, id: (T) -> String): Appended<T> {
    val seen = loaded.mapTo(HashSet(), id)
    val fresh = page.filter { seen.add(id(it)) }
    val items = loaded + fresh
    return Appended(items, complete = fresh.isEmpty() || items.size >= total)
}

/** How close to the end of a list the next page starts loading, in rows. */
private const val LOAD_AHEAD_ROWS = 5

/**
 * Calls [onLoadMore] when the last visible row comes within [LOAD_AHEAD_ROWS] of the end of the list, and again each
 * time the list grows while still near its end (a page too short to fill the screen loads the next one too).
 */
@Composable
fun LoadMoreEffect(listState: LazyListState, onLoadMore: () -> Unit) {
    val load by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val nearEnd = info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - LOAD_AHEAD_ROWS
            nearEnd to info.totalItemsCount
        }
            .distinctUntilChanged()
            .filter { (nearEnd, _) -> nearEnd }
            .collect { load() }
    }
}

/** The last row of a list that loads in pages: a spinner while the next page loads, or Retry if it failed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingMoreRow(failed: Boolean, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        if (failed) {
            TextButton(onClick = onRetry) { Text("Couldn't load more. Retry") }
        } else {
            LoadingIndicator()
        }
    }
}
