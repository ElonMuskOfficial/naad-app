package com.sahaj.naad.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.sahaj.naad.AppContainer
import com.sahaj.naad.ui.designsystem.MiniPlayer
import com.sahaj.naad.ui.feature.home.HomeScreen
import kotlinx.serialization.Serializable

@Serializable
data object HomeKey : NavKey

@Serializable
data object SearchKey : NavKey

@Serializable
data object LikedKey : NavKey

private data class TopLevelTab(val key: NavKey, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TopLevelTab(HomeKey, "Home", Icons.Filled.Home),
    TopLevelTab(SearchKey, "Search", Icons.Filled.Search),
    TopLevelTab(LikedKey, "Liked", Icons.Filled.Favorite),
)

/**
 * App shell: bottom tabs plus a Navigation 3 back stack.
 * Selecting a tab resets the stack to that tab; detail screens (Phase 3) push on top of it.
 */
@Composable
fun NaadApp(container: AppContainer) {
    val backStack = rememberNavBackStack(HomeKey)
    val playerState by container.playerConnection.state.collectAsStateWithLifecycle()
    val currentTopLevel = backStack.firstOrNull() ?: HomeKey

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            Column {
                MiniPlayer(
                    state = playerState,
                    onTogglePlayPause = container.playerConnection::togglePlayPause,
                    onNext = container.playerConnection::next,
                )
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTopLevel == tab.key,
                            onClick = {
                                if (currentTopLevel != tab.key) {
                                    backStack.clear()
                                    backStack.add(tab.key)
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavDisplay(
            backStack = backStack,
            modifier = Modifier.padding(innerPadding),
            onBack = { backStack.removeLastOrNull() },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<HomeKey> { HomeScreen(container) }
                entry<SearchKey> { Placeholder("Search") }
                entry<LikedKey> { Placeholder("Liked songs") }
            },
        )
    }
}

@Composable
private fun Placeholder(title: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(title)
    }
}
