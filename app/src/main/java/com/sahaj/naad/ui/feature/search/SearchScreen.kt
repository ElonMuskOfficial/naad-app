package com.sahaj.naad.ui.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.R
import com.sahaj.naad.model.SearchType
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.LoadStateContent
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.EntityRow
import kotlinx.coroutines.launch

/**
 * Search, built on Material 3's contained search bar: a collapsed [SearchBar] that expands full screen to type in
 * (as in Material's own sample), then collapses again on Search so the results show on the screen under it.
 * While typing, the expanded bar lists autocomplete suggestions; choosing one searches for it on the matching tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<SearchViewModel>(factory = SearchViewModel.factory(container.jioSaavn))
    val results by vm.results.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    // The contained style: a persistent filled container with expressive motion and a rounded shape that stays
    // when the bar expands, not the divided (baseline) style with a divider between the bar and its content.
    val searchBarState = rememberContainedSearchBarState()
    val searchBarColors = SearchBarDefaults.containedColors(state = searchBarState)
    val scope = rememberCoroutineScope()

    val inputField = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = vm.queryState,
            searchBarState = searchBarState,
            colors = searchBarColors.inputFieldColors,
            onSearch = {
                vm.submit()
                scope.launch { searchBarState.animateToCollapsed() }
            },
            placeholder = { Text("Songs, albums, artists, playlists") },
            leadingIcon = {
                if (searchBarState.currentValue == SearchBarValue.Expanded) {
                    IconButton(onClick = { scope.launch { searchBarState.animateToCollapsed() } }) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                } else {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                }
            },
            trailingIcon = {
                if (vm.queryState.text.isNotEmpty()) {
                    IconButton(onClick = vm::clear) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear")
                    }
                }
            },
        )
    }

    Scaffold(
        topBar = {
            SearchBar(
                state = searchBarState,
                inputField = inputField,
                colors = searchBarColors,
                // The same 16 dp side margin as the chips and rows under it.
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ExpandedFullScreenContainedSearchBar(state = searchBarState, inputField = inputField, colors = searchBarColors) {
                if (suggestions.isEmpty()) {
                    EmptyMessage("Type what you want to hear, then press search.")
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(suggestions) { suggestion ->
                            ListItem(
                                onClick = {
                                    vm.chooseSuggestion(suggestion)
                                    scope.launch { searchBarState.animateToCollapsed() }
                                },
                                leadingContent = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                                supportingContent = {
                                    Text(listOfNotNull(suggestion.type.singular(), suggestion.detail).joinToString(" · "))
                                },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                content = { Text(suggestion.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
        },
        // The screen sits inside the app's own Scaffold, which already pads for the bottom bar.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(SearchType.entries) { _, type ->
                    FilterChip(
                        selected = vm.type == type,
                        onClick = { vm.selectType(type) },
                        label = { Text(type.label()) },
                    )
                }
            }

            Box(Modifier.weight(1f).fillMaxSize()) {
                val current = results
                if (current == null) {
                    EmptyMessage("Search for songs, albums, artists and playlists.")
                } else {
                    LoadStateContent(current, onRetry = vm::retry) { page ->
                        if (page.items.isEmpty()) {
                            EmptyMessage("No results for “${vm.submittedQuery.orEmpty()}”.")
                            return@LoadStateContent
                        }
                        val tracks = page.items.filterIsInstance<Track>()
                        LazyColumn(Modifier.fillMaxSize()) {
                            itemsIndexed(page.items) { _, entity ->
                                EntityRow(entity, actions = actions, onClick = {
                                    if (entity is Track) {
                                        container.playerConnection.play(tracks, tracks.indexOf(entity))
                                    } else {
                                        destinations.open(entity)
                                    }
                                })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun SearchType.singular() = when (this) {
    SearchType.Songs -> "Song"
    SearchType.Albums -> "Album"
    SearchType.Artists -> "Artist"
    SearchType.Playlists -> "Playlist"
}

private fun SearchType.label() = when (this) {
    SearchType.Songs -> "Songs"
    SearchType.Albums -> "Albums"
    SearchType.Artists -> "Artists"
    SearchType.Playlists -> "Playlists"
}
