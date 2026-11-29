package com.sahaj.naad.ui.common

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PullToRefresh(vm: ResourceViewModel<*>, content: @Composable () -> Unit) {
    val refreshing by vm.isRefreshing.collectAsStateWithLifecycle()
    val snackbars = LocalSnackbars.current
    LaunchedEffect(vm, snackbars) {
        vm.refreshFailures.collect { snackbars?.show(it.userMessage()) }
    }
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = vm::refresh,
        // The pull gesture has no equivalent for screen-reader users, so offer the same thing as an action.
        modifier = Modifier.fillMaxSize().semantics {
            customActions = listOf(CustomAccessibilityAction("Refresh") { vm.refresh(); true })
        },
    ) {
        content()
    }
}
