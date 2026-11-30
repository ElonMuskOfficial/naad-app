package com.thethinkers.naad.ui.designsystem

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.thethinkers.naad.model.Track
import com.thethinkers.naad.playback.PlayerState

/**
 * Songs as swipeable pages in playback order, kept in step with the player: swiping left or right goes to the next or
 * previous song, the page follows the finger and snaps back if let go early, the first and last songs go no further,
 * and landing on a song plays it (even when paused). When the song changes any other way (it ended, or was picked
 * elsewhere), the pager scrolls to it. Compose's [HorizontalPager] over [PlayerState.playOrder], which comes from
 * Media3's timeline, so shuffle is followed.
 */
@Composable
fun QueuePager(
    state: PlayerState,
    onSkipTo: (queueIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable (Track) -> Unit,
) {
    val order = state.playOrder
    val currentPage = order.indexOf(state.currentIndex).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = currentPage) { order.size }
    val latestOrder by rememberUpdatedState(order)
    val latestCurrent by rememberUpdatedState(state.currentIndex)
    val latestSkip by rememberUpdatedState(onSkipTo)

    // Only a page the user dragged to changes the song; a page reached by following the player never does, so a
    // follow animation cut short on an in-between page can't change the song.
    val dragged by pagerState.interactionSource.collectIsDraggedAsState()
    var userSwiped by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) userSwiped = true }
    // The player moved on (a song ended, Next was pressed, one was picked in the queue): follow it, unless the user is
    // mid-swipe (their swipe decides the song).
    LaunchedEffect(currentPage, order.size) {
        if (pagerState.currentPage != currentPage && !dragged && !userSwiped) pagerState.animateScrollToPage(currentPage)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.isScrollInProgress to pagerState.settledPage }.collect { (scrolling, settled) ->
            if (scrolling || !userSwiped) return@collect
            userSwiped = false
            val index = latestOrder.getOrNull(settled) ?: return@collect
            if (index != latestCurrent) latestSkip(index)
        }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier,
        key = { p -> state.queue.getOrNull(order.getOrNull(p) ?: -1)?.key ?: p },
    ) { p ->
        state.queue.getOrNull(order.getOrNull(p) ?: -1)?.track?.let { page(it) }
    }
}

