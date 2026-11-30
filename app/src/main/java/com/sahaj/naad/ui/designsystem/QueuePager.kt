package com.sahaj.naad.ui.designsystem

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sahaj.naad.model.Track
import com.sahaj.naad.playback.PlayerState

/**
 * Songs as swipeable pages in playback order, kept in step with the player, as YouTube Music's mini player and its
 * full player's artwork behave (observed on its app): swiping left or right goes to the next or previous song, the
 * page follows the finger and snaps back if let go early, the first and last songs go no further, and landing on a
 * song plays it (even when paused). When the song changes any other way (it ended, or was picked elsewhere), the
 * pager scrolls to it. Compose's [HorizontalPager] over [PlayerState.playOrder], which comes from Media3's timeline,
 * so shuffle is followed. Used by the mini player and the full player.
 */
@Composable
fun QueuePager(
    state: PlayerState,
    onSkipTo: (queueIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    pageSpacing: Dp = 0.dp,
    page: @Composable (Track) -> Unit,
) {
    val order = state.playOrder
    val currentPage = order.indexOf(state.currentIndex).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = currentPage) { order.size }
    val latestOrder by rememberUpdatedState(order)
    val latestCurrent by rememberUpdatedState(state.currentIndex)
    val latestSkip by rememberUpdatedState(onSkipTo)

    // Only a page the user dragged to changes the song. The mini player and the full player each have a pager, and
    // both follow the player; when a follow animation was cut short by another song change, its pager came to rest
    // on an in-between song, which then changed the song again, and the two pagers kept correcting each other (the
    // song jumped several places). Pages reached by following the player never trigger a change.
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
        pageSpacing = pageSpacing,
        // One page per fling, as in YouTube Music, however fast the swipe.
        flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
        key = { p -> state.queue.getOrNull(order.getOrNull(p) ?: -1)?.key ?: p },
    ) { p ->
        state.queue.getOrNull(order.getOrNull(p) ?: -1)?.track?.let { page(it) }
    }
}

