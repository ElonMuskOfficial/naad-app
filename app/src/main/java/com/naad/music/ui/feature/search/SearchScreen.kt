package com.naad.music.ui.feature.search

import com.naad.music.ui.designsystem.PageTopPadding
import com.naad.music.ui.designsystem.PageBottomPadding
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.CarouselSection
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
import androidx.compose.foundation.lazy.LazyListState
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
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.MediaEntity
import com.naad.music.data.map
import com.naad.music.data.SourceResult
import com.naad.music.model.MoreLink
import com.naad.music.model.SearchPage
import com.naad.music.model.Section
import com.naad.music.model.SearchType
import com.naad.music.model.Suggestion
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadMoreEffect
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.ResourceContent
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.EntityRow
import com.naad.music.ui.designsystem.screenMargin

/**
 * Search: an ordinary page with one text field at the top, focused when the page opens.
 * While you type, the page lists autocomplete suggestions; searching (the keyboard's search key, or choosing a
 * suggestion) swaps them for the results, under the type chips, on the same page. Back from the results returns to the
 * suggestions for what was typed, with the keyboard open; Back, or the field's arrow, anywhere else leaves Search for
 * Home. With nothing typed the page shows browse rows. The field is Material's search bar input field in a rounded
 * container; the modal search view is not used, because it holds the suggestions and results in a window of its own.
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

    // Opening Search puts the cursor in the field (unless a search is already on screen).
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

    /**
     * A song starts on its own and opens the full player; autoplay (`AutoplayRadio`) follows it with similar songs, as in
     * JioSaavn, instead of the other results. Anything else opens its own page.
     */
    val open: (MediaEntity, List<Track>) -> Unit = { entity, _ ->
        if (entity is Track) {
            container.playerConnection.play(listOf(entity))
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
                    ResultsList(
                        results = current,
                        query = vm.submittedQuery.orEmpty(),
                        actions = actions,
                        onRetry = vm::retry,
                        onOpen = open,
                        paging = ResultsPaging(vm.hasMore, vm.loadMoreFailed, vm::loadMore),
                    )
                }
                vm.queryState.text.isBlank() -> BrowseSections(container, open, destinations.openSeeAll)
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
 * What the page shows with nothing typed: JioSaavn's top searches, then the New Releases, Top Charts and Editorial
 * Picks rows of the home feed (the same call as Home), each with its "See all".
 */
@Composable
private fun BrowseSections(
    container: AppContainer,
    open: (MediaEntity, List<Track>) -> Unit,
    onSeeAll: (String, MoreLink) -> Unit,
) {
    val vm = viewModel<ResourceViewModel<List<Section>>>(
        key = "searchBrowse",
        factory = ResourceViewModel.factory {
            // JioSaavn's top searches first (a bonus: left out if that call fails), then three home rows, picked by
            // their keys, which stay put when JioSaavn renames a row.
            val top = (container.jioSaavn.topSearches() as? SourceResult.Success)?.value.orEmpty()
            container.jioSaavn.home().map { sections ->
                val browse = sections.filter { it.key in BROWSE_KEYS }
                if (top.isEmpty()) browse else listOf(Section("Trending searches", top, key = "top_searches")) + browse
            }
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
                CarouselSection(
                    section.title,
                    section.items,
                    onClick = { open(it, tracks) },
                    onSeeAll = section.more?.let { more -> { onSeeAll(section.title, more) } },
                )
            }
        }
    }
}

/** The home rows Search shows with nothing typed: new releases, charts and editorial playlists. */
private val BROWSE_KEYS = setOf("new_albums", "charts", "top_playlists")

@Composable
private fun TypeChips(selected: SearchType, onSelect: (SearchType) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(SearchType.entries) { _, type ->
            // Material's elevated filter chip: unselected it has the container grey, as the search bar does; selected,
            // the theme's primary role (white with dark text), as the app's other selected states.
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
                // ListItem keeps a minimum height set by the caller: the one-line height (56 dp) with less vertical
                // padding gives compact two-line rows of about 60 dp, instead of Material's 72 dp.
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

/** Whether more results can load, whether the last try failed, and how to load them. */
private class ResultsPaging(val hasMore: Boolean, val failed: Boolean, val loadMore: () -> Unit)

/** The results, 20 at a time: the next page loads as the list nears its end. */
@Composable
private fun ResultsList(
    results: LoadState<SearchPage>,
    query: String,
    actions: TrackActions,
    onRetry: () -> Unit,
    onOpen: (MediaEntity, List<Track>) -> Unit,
    paging: ResultsPaging,
) {
    LoadStateContent(results, onRetry = onRetry) { page ->
        if (page.items.isEmpty()) {
            EmptyMessage("No results for “$query”.")
            return@LoadStateContent
        }
        val tracks = page.items.filterIsInstance<Track>()
        // A new search (another query or type) starts at the top of a fresh list.
        val listState = remember(query, page.type) { LazyListState() }
        if (paging.hasMore && !paging.failed) LoadMoreEffect(listState, paging.loadMore)
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = PageBottomPadding)) {
            itemsIndexed(page.items) { _, entity ->
                EntityRow(entity, actions = actions, onClick = { onOpen(entity, tracks) })
            }
            if (paging.hasMore) item(key = "loading-more") { LoadingMoreRow(paging.failed, paging.loadMore) }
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
