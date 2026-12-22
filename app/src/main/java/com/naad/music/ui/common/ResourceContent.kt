package com.naad.music.ui.common

import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * A screen's [LoadStateContent] for a [ResourceViewModel]: spinner, error with Retry, or the loaded [content]
 * inside pull to refresh. [content] must scroll for the pull to start. Refreshing keeps the content on screen,
 * and a failed refresh shows a message instead of replacing it.
 */
@Composable
fun <T> ResourceContent(
    vm: ResourceViewModel<T>,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LoadStateContent(state, onRetry = vm::reload, modifier = modifier) { value ->
        PullToRefresh(vm) { content(value) }
    }
}

/** Material's pull to refresh with its Material 3 Expressive indicator (the shape-morphing loading indicator). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PullToRefresh(vm: ResourceViewModel<*>, content: @Composable () -> Unit) {
    val refreshing by vm.isRefreshing.collectAsStateWithLifecycle()
    val state = rememberPullToRefreshState()
    val snackbars = LocalSnackbars.current
    LaunchedEffect(vm, snackbars) {
        vm.refreshFailures.collect { snackbars?.show(it.userMessage()) }
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = vm::refresh,
        modifier = Modifier.fillMaxSize(),
        state = state,
        indicator = {
            // No container, in Primary: the same look as the app's other loading indicators.
            PullToRefreshDefaults.LoadingIndicator(
                state = state,
                isRefreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter),
                containerColor = Color.Transparent,
                color = MaterialTheme.colorScheme.primary,
                elevation = 0.dp,
            )
        },
    ) {
        content()
    }
}
