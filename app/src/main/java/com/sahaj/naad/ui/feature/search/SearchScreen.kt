package com.sahaj.naad.ui.feature.search

import com.sahaj.naad.ui.designsystem.PageTopPadding
import com.sahaj.naad.ui.designsystem.PageBottomPadding
import com.sahaj.naad.ui.designsystem.SectionGap
import com.sahaj.naad.ui.designsystem.CarouselSection
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ElevatedFilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sahaj.naad.AppContainer
import com.sahaj.naad.R
import com.sahaj.naad.model.MediaEntity
import com.sahaj.naad.data.map
import com.sahaj.naad.model.SearchPage
import com.sahaj.naad.model.Section
import com.sahaj.naad.model.SearchType
import com.sahaj.naad.model.Suggestion
import com.sahaj.naad.model.Track
import com.sahaj.naad.ui.Destinations
import com.sahaj.naad.ui.common.EmptyMessage
import com.sahaj.naad.ui.common.LoadState
import com.sahaj.naad.ui.common.LoadStateContent
import com.sahaj.naad.ui.common.ResourceContent
import com.sahaj.naad.ui.common.ResourceViewModel
import com.sahaj.naad.ui.common.TrackActions
import com.sahaj.naad.ui.common.rememberTrackActions
import com.sahaj.naad.ui.designsystem.EntityRow
import com.sahaj.naad.ui.designsystem.screenMargin

/**
 * Search, laid out as in YouTube Music: an ordinary page with one text field at the top, focused when the page opens.
 * While you type, the page lists autocomplete suggestions; searching (the keyboard's search key, or choosing a
 * suggestion) swaps them for the results, under the type chips, on the same page. Back from the results returns to the
 * suggestions for what was typed, with the keyboard open; Back, or the field's arrow, anywhere else leaves Search for
 * Home. With nothing typed the page shows browse rows. The field is Material's search bar input field in a rounded container; the
 * modal search view is not used, because it holds the suggestions and results in a window of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(container: AppContainer, destinations: Destinations) {
    val vm = viewModel<SearchViewModel>(factory = SearchViewModel.factory(container.jioSaavn))
    val results by vm.results.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    // The input field wants a search bar state; this page is always "expanded" (the field is simply there).
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    val showingResults = vm.showingResults

    // Opening Search puts the cursor in the field, as YouTube Music does (unless a search is already on screen).
    LaunchedEffect(Unit) { if (!vm.showingResults) focusRequester.requestFocus() }

    fun backToSuggestions() {
        vm.backToSuggestions()
        focusRequester.requestFocus()
    }
    /** The back arrow and the system Back: results go back to the suggestions; anything else leaves Search for Home. */
    fun back() {
        if (vm.showingResults) backToSuggestions() else destinations.goHome()
    }
    // The keyboard takes the first system Back itself, as everywhere; this handles the ones after it.
    BackHandler { back() }

    /** A song starts and opens the full player, as in YouTube Music; anything else opens its own page. */
    val open: (MediaEntity, List<Track>) -> Unit = { entity, tracks ->
        if (entity is Track) {
            container.playerConnection.play(tracks, tracks.indexOf(entity))
            destinations.openPlayer()
        } else {
            destinations.open(entity)
        }
    }

    Scaffold(
        topBar = {
            // No status bar padding here: the app's Scaffold already pads every screen below the status bar.
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 8.dp),
                shape = SearchBarDefaults.inputFieldShape,
                color = SearchBarDefaults.colors().containerColor,
            ) {
                SearchBarDefaults.InputField(
                    textFieldState = vm.queryState,
                    searchBarState = searchBarState,
                    onSearch = {
                        vm.submit()
                        focusManager.clearFocus()
                    },
                    modifier = Modifier
                        .focusRequester(focusRequester)
                        // Tapping the field while results are showing goes back to editing the query.
                        .onFocusChanged { if (it.isFocused && vm.showingResults) vm.backToSuggestions() },
                    // YouTube Music's hint, on one line (the longer hint this replaced wrapped in the narrow field).
                    placeholder = { Text("Type to search", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = {
                        IconButton(onClick = ::back) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                    },
                    trailingIcon = {
                        if (vm.queryState.text.isNotEmpty()) {
                            IconButton(onClick = { vm.clear(); focusRequester.requestFocus() }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear")
                            }
                        }
                    },
                )
            }
        },
        // The screen sits inside the app's own Scaffold, which already pads for the bottom bar.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val current = results
            when {
                showingResults && current != null -> {
                    TypeChips(vm.type, vm::selectType)
                    ResultsList(current, vm.submittedQuery.orEmpty(), actions, vm::retry, open)
                }
                vm.queryState.text.isBlank() -> BrowseSections(container, open)
                suggestions.isNotEmpty() -> SuggestionList(
                    suggestions = suggestions,
                    onChoose = {
                        vm.chooseSuggestion(it)
                        focusManager.clearFocus()
                    },
                )
                // Typing, before the suggestions for it have arrived.
                else -> Unit
            }
        }
    }
}

/**
 * What the page shows with nothing typed, as YouTube Music shows browse content there: the New releases, Charts and Top
 * playlists rows of the home feed (the same call as Home, no other API).
 */
@Composable
private fun BrowseSections(container: AppContainer, open: (MediaEntity, List<Track>) -> Unit) {
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        key = "searchBrowse",
        factory = ResourceViewModel.factory {
            container.jioSaavn.home().map { sections -> sections.filter { it.title in BROWSE_SECTIONS } }
        },
    )
    ResourceContent(vm) { sections ->
        // The search bar keeps 8 dp below itself, so with the page's top padding the first title is one section gap
        // below the bar, as the Home heading is above its first section.
        LazyColumn(
            contentPadding = PaddingValues(top = PageTopPadding, bottom = PageBottomPadding),
            verticalArrangement = Arrangement.spacedBy(SectionGap),
        ) {
            items(sections) { section ->
                val tracks = section.items.filterIsInstance<Track>()
                CarouselSection(section.title, section.items, onClick = { open(it, tracks) })
            }
        }
    }
}

private val BROWSE_SECTIONS = setOf("New releases", "Charts", "Top playlists")

@Composable
private fun TypeChips(selected: SearchType, onSelect: (SearchType) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(SearchType.entries) { _, type ->
            // Material's elevated filter chip: unselected it has the container grey (surfaceContainerLow), the same
            // as the search bar above it. Selected, it takes the theme's primary role (white with dark text), as
            // the app's selected states and main action are, and as YouTube Music shows its selected chip.
            ElevatedFilterChip(
                selected = selected == type,
                onClick = { onSelect(type) },
                label = { Text(type.label()) },
                colors = FilterChipDefaults.elevatedFilterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
}

/**
 * Suggestions as Material list items with only a search icon. Each is a one-line-tall two-line item: the
 * supporting text is kept to one line, so every row is the same compact height.
 */
@Composable
private fun SuggestionList(suggestions: List<Suggestion>, onChoose: (Suggestion) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(suggestions) { suggestion ->
            ListItem(
                onClick = { onChoose(suggestion) },
                // Material's two-line minimum (72 dp) left wide gaps between these short rows. ListItem keeps a
                // minimum height set by the caller, so this one-line height (56 dp) with less vertical padding gives
                // compact two-line rows of about 60 dp.
                modifier = Modifier.heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = screenMargin(), vertical = 8.dp),
                leadingContent = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                supportingContent = {
                    Text(
                        listOfNotNull(suggestion.type.singular(), suggestion.detail).joinToString(" · "),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                content = { Text(suggestion.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun ResultsList(
    results: LoadState<SearchPage>,
    query: String,
    actions: TrackActions,
    onRetry: () -> Unit,
    onOpen: (MediaEntity, List<Track>) -> Unit,
) {
    LoadStateContent(results, onRetry = onRetry) { page ->
        if (page.items.isEmpty()) {
            EmptyMessage("No results for “$query”.")
            return@LoadStateContent
        }
        val tracks = page.items.filterIsInstance<Track>()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            itemsIndexed(page.items) { _, entity ->
                // As in YouTube Music, liking a result is in its ⋮ sheet, not on the row.
                EntityRow(entity, actions = actions, showLike = false, onClick = { onOpen(entity, tracks) })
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
