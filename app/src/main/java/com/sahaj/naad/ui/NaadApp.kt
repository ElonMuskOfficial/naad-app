package com.sahaj.naad.ui

import androidx.compose.ui.res.painterResource
import com.sahaj.naad.R
import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.sahaj.naad.AppContainer
import com.sahaj.naad.ui.common.LocalSnackbars
import com.sahaj.naad.ui.common.Snackbars
import com.sahaj.naad.ui.common.sheetSwipe
import com.sahaj.naad.ui.designsystem.MiniPlayer
import com.sahaj.naad.ui.feature.album.AlbumScreen
import com.sahaj.naad.ui.feature.artist.ArtistScreen
import com.sahaj.naad.ui.feature.home.HomeScreen
import com.sahaj.naad.ui.feature.liked.LikedScreen
import com.sahaj.naad.ui.feature.player.FullPlayerScreen
import com.sahaj.naad.ui.feature.player.QueueScreen
import com.sahaj.naad.ui.feature.playlist.PlaylistScreen
import com.sahaj.naad.ui.feature.search.SearchScreen
import kotlinx.serialization.Serializable

@Serializable
data object HomeKey : NavKey

@Serializable
data object SearchKey : NavKey

@Serializable
data object LikedKey : NavKey

/** Detail screens. The ids are the prefixed `saavn:<id>` form used everywhere in the app. */
@Serializable
data class AlbumKey(val id: String) : NavKey

@Serializable
data class ArtistKey(val id: String) : NavKey

@Serializable
data class PlaylistKey(val id: String) : NavKey

/** Like YouTube Music, the selected tab is the one with a *filled* icon; the others are outlines. */
private data class TopLevelTab(
    val key: NavKey,
    val label: String,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
)

private val tabs = listOf(
    TopLevelTab(HomeKey, "Home", R.drawable.ic_home, R.drawable.ic_home_filled),
    TopLevelTab(SearchKey, "Search", R.drawable.ic_search, R.drawable.ic_search),
    TopLevelTab(LikedKey, "Liked", R.drawable.ic_favorite, R.drawable.ic_favorite_filled),
)

/**
 * App shell: bottom tabs plus a Navigation 3 back stack.
 * Selecting a tab resets the stack to that tab (or pops back to its root if it's already selected);
 * album, artist and playlist screens push on top of it. The full player is an overlay that slides
 * up over everything from the mini player and closes with back.
 */
@Composable
fun NaadApp(container: AppContainer) {
    val backStack = rememberNavBackStack(HomeKey)
    val playerState by container.playerConnection.state.collectAsStateWithLifecycle()
    val connectedPlayer by container.playerConnection.player.collectAsStateWithLifecycle()
    val currentTopLevel = backStack.firstOrNull() ?: HomeKey
    val destinations = remember(backStack) {
        Destinations(
            openAlbum = { backStack.add(AlbumKey(it)) },
            openArtist = { backStack.add(ArtistKey(it)) },
            openPlaylist = { backStack.add(PlaylistKey(it)) },
            back = { backStack.removeLastOrNull() },
        )
    }

    var playerExpanded by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    val hasTrack = playerState.track != null
    // Don't let the player or queue pop open on their own the next time something starts playing.
    LaunchedEffect(hasTrack) {
        if (!hasTrack) {
            playerExpanded = false
            queueOpen = false
        }
    }

    /** Back closes the topmost overlay (queue, then player). Returns false if there was none. */
    val closeOverlay: () -> Boolean = {
        when {
            queueOpen -> { queueOpen = false; true }
            playerExpanded -> { playerExpanded = false; true }
            else -> false
        }
    }

    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val snackbars = remember(snackbarHost, scope) { Snackbars(snackbarHost, scope) }
    // The height of the mini player and navigation bar, so the snackbar can sit above them when no overlay is open.
    var bottomBarHeight by remember { mutableStateOf(0.dp) }
    LaunchedEffect(container) {
        container.playerConnection.messages.collect { message ->
            snackbarHost.currentSnackbarData?.dismiss()
            snackbarHost.showSnackbar(message)
        }
    }

    CompositionLocalProvider(LocalSnackbars provides snackbars) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    Column {
                        val mediaPlayer = connectedPlayer
                        if (mediaPlayer != null && hasTrack) {
                            MiniPlayer(
                                player = mediaPlayer,
                                bitmapLoader = container.bitmapLoader,
                                onClick = { playerExpanded = true },
                            )
                        }
                        NavigationBar {
                            tabs.forEach { tab ->
                                val selected = currentTopLevel == tab.key
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (currentTopLevel != tab.key) {
                                            backStack.clear()
                                            backStack.add(tab.key)
                                        } else {
                                            while (backStack.size > 1) backStack.removeLastOrNull()
                                        }
                                    },
                                    icon = {
                                        Icon(painterResource(if (selected) tab.selectedIcon else tab.icon), contentDescription = null)
                                    },
                                    label = { Text(tab.label) },
                                    // YouTube Music: every icon and label is the same white; the selected tab is the
                                    // filled icon. No pill, and no grey for the others.
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = Color.Transparent,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                SideEffect { bottomBarHeight = innerPadding.calculateBottomPadding() }
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.padding(innerPadding),
                    // NavDisplay's back handler outranks ours whenever there is something to pop, so it has
                    // to know about the overlays: back closes the queue, then the player, before a screen.
                    onBack = { if (!closeOverlay()) backStack.removeLastOrNull() },
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    entryProvider = entryProvider {
                        entry<HomeKey> { HomeScreen(container, destinations) }
                        entry<SearchKey> { SearchScreen(container, destinations) }
                        entry<LikedKey> { LikedScreen(container) }
                        entry<AlbumKey> { AlbumScreen(it.id, container, destinations) }
                        entry<ArtistKey> { ArtistScreen(it.id, container, destinations) }
                        entry<PlaylistKey> { PlaylistScreen(it.id, container, destinations) }
                    },
                )
            }

            // Covers the case NavDisplay's handler is inactive (only one screen on the stack).
            BackHandler(enabled = playerExpanded || queueOpen) { closeOverlay() }

            AnimatedVisibility(
                visible = playerExpanded && hasTrack,
                modifier = Modifier.fillMaxSize(),
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                // Drag down to close, like a bottom sheet; drag up to open Up next.
                Surface(
                    Modifier.fillMaxSize().sheetSwipe(onDismiss = { playerExpanded = false }, onSwipeUp = { queueOpen = true }),
                ) {
                    FullPlayerScreen(
                        container = container,
                        onCollapse = { playerExpanded = false },
                        onOpenQueue = { queueOpen = true },
                        modifier = Modifier.systemBarsPadding(),
                    )
                }
            }

            AnimatedVisibility(
                visible = queueOpen && hasTrack,
                modifier = Modifier.fillMaxSize(),
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                // The queue is a #212121 sheet in YouTube Music, a step lighter than the black player.
                Surface(
                    Modifier.fillMaxSize().sheetSwipe(onDismiss = { queueOpen = false }),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    QueueScreen(
                        container = container,
                        onClose = { queueOpen = false },
                        modifier = Modifier.systemBarsPadding(),
                    )
                }
            }

            // Above the player and queue overlays, so messages (errors, Undo) show while they are open too.
            SnackbarHost(
                hostState = snackbarHost,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (hasTrack && (playerExpanded || queueOpen)) Modifier.navigationBarsPadding() else Modifier.padding(bottom = bottomBarHeight)),
            )
        }
    }
}
