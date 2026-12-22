package com.naad.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.savedstate.compose.serialization.serializers.MutableStateSerializer

/**
 * One back stack per tab, as in Navigation 3's guide for bottom navigation: each tab keeps its pages and their state
 * while another is open, and Home is underneath, so Back from any tab's first page returns to Home and leaves the app
 * from there. Saved across rotation and process death.
 */
@Composable
fun rememberNavigationState(startTab: NavKey, tabs: List<NavKey>): NavigationState {
    val tab = rememberSerializable(startTab, serializer = MutableStateSerializer(NavKeySerializer())) { mutableStateOf(startTab) }
    val backStacks = tabs.associateWith { rememberNavBackStack(it) }
    return remember(startTab, tabs) { NavigationState(startTab, tab, backStacks) }
}

class NavigationState(
    private val startTab: NavKey,
    tab: MutableState<NavKey>,
    private val backStacks: Map<NavKey, NavBackStack<NavKey>>,
) {
    /** The selected tab. */
    var tab: NavKey by tab
        private set

    private val currentStack get() = backStacks.getValue(tab)

    /** Opens a page on top of the current tab. A second tap on what has just been opened changes nothing. */
    fun open(page: NavKey) {
        if (currentStack.last() != page) currentStack.add(page)
    }

    /** Switches to [newTab] where the user left it; the selected tab again goes back to its first page. */
    fun selectTab(newTab: NavKey) {
        if (newTab == tab) {
            while (currentStack.size > 1) currentStack.removeLastOrNull()
        } else {
            tab = newTab
        }
    }

    /** The page before this one; from a tab's first page, Home. */
    fun back() {
        if (currentStack.size > 1) currentStack.removeLastOrNull() else tab = startTab
    }

    /** What the user can go back through: Home's pages, then the selected tab's. */
    @Composable
    fun entries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        // Every tab's entries are decorated, shown or not: that is what keeps their state.
        val entries = backStacks.mapValues { (_, stack) ->
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                entryProvider = entryProvider,
            )
        }
        return setOf(startTab, tab).flatMap { entries.getValue(it) }
    }
}
