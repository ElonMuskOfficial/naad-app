package com.naad.music.ui.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.naad.music.AppContainer
import com.naad.music.R
import com.naad.music.model.MediaEntity
import com.naad.music.model.SearchGroup
import com.naad.music.model.SearchGroupKind
import com.naad.music.model.SearchPage
import com.naad.music.model.SearchType
import com.naad.music.model.TopResults
import com.naad.music.model.Track
import com.naad.music.ui.Destinations
import com.naad.music.ui.common.EmptyMessage
import com.naad.music.ui.common.ErrorMessage
import com.naad.music.ui.common.LoadMoreEffect
import com.naad.music.ui.common.LoadState
import com.naad.music.ui.common.LoadStateContent
import com.naad.music.ui.common.LoadingMoreRow
import com.naad.music.ui.common.ResourceViewModel
import com.naad.music.ui.common.TrackActions
import com.naad.music.ui.common.rememberTrackActions
import com.naad.music.ui.designsystem.Artwork
import com.naad.music.ui.designsystem.HeaderToRow
import com.naad.music.ui.designsystem.ListArtworkSize
import com.naad.music.ui.designsystem.ListRow
import com.naad.music.ui.designsystem.LocalNowPlaying
import com.naad.music.ui.designsystem.SectionGap
import com.naad.music.ui.designsystem.SectionHeader
import com.naad.music.ui.designsystem.SectionSpacing
import com.naad.music.ui.designsystem.TrackRow
import com.naad.music.ui.designsystem.isPerson
import com.naad.music.ui.designsystem.screenMargin
import com.naad.music.ui.designsystem.subtitleText
import com.naad.music.ui.designsystem.titleText
import com.naad.music.ui.feature.browse.ChannelGridPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** What Now Playing says a song from Search plays from. */
private const val SEARCH_SOURCE = "Search"

/** Items per group in the top results; "See all" opens the rest. */
private const val GROUP_SIZE = 3

/** Rows of Browse tiles under Search's idle page; "See all" opens Browse. */
private const val BROWSE_ROWS = 3

/**
 * Search (Figma "Search · Phone", "Search · Suggestions typing", "Search · Results Songs"), one text field over three
 * states (see [SearchViewModel]):
 * - nothing typed: Recent Searches (each removable, and Clear for all), JioSaavn's Trending Searches, and the first
 *   rows of Browse with "See all";
 * - typing: JioSaavn's top results for the text (Top Result, then its groups, each with "See all");
 * - after searching: the filter chips (All, Songs, Albums, Artists, Playlists) and the results for the chip.
 * The field's arrow and Back go back to nothing typed; Back from there goes Home.
 *
 * The field is Material's search bar input field in its rounded container, not the modal search view, which would hold
 * the suggestions and results in a window of its own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(container: AppContainer, destinations: Destinations) {
    val history = remember(container) { container.library.asSearchHistory() }
    // JioSaavn answers in the chosen languages, so a new choice starts Search afresh (as Home does).
    val languages by container.languages.languages.collectAsStateWithLifecycle(initialValue = null)
    val languageKey = languages?.joinToString(",") ?: return
    val vm = viewModel<SearchViewModel>(key = "search-$languageKey", factory = SearchViewModel.factory(container.jioSaavn, history))
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    val topResults by vm.topResults.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val actions = rememberTrackActions(container)
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val typed = vm.queryState.text.isNotEmpty()
    val active = focused || typed

    fun leave() {
        vm.clear()
        focusManager.clearFocus()
    }
    // The keyboard takes the first system Back itself, as everywhere; this handles the ones after it.
    BackHandler(enabled = active) { leave() }

    /** A result opened or played: the search that found it goes into Recent Searches. */
    val openResult: (MediaEntity) -> Unit = { entity ->
        vm.recordOpened()
        open(entity, container, destinations)
    }

    Column(Modifier.fillMaxSize()) {
        SearchField(
            vm = vm,
            active = active,
            onSearch = {
                vm.submit()
                focusManager.clearFocus()
            },
            onBack = ::leave,
            onClear = {
                vm.clear()
                focusRequester.requestFocus()
            },
            modifier = Modifier.focusRequester(focusRequester).onFocusChanged { focused = it.isFocused },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.showingResults -> Column(Modifier.fillMaxSize()) {
                    FilterChips(vm.filter, vm::selectFilter)
                    val query = vm.submittedQuery.orEmpty()
                    val currentResults = results
                    val currentTop = topResults
                    if (vm.filter == null && currentTop != null) {
                        LoadStateContent(currentTop, onRetry = vm::retry) { top ->
                            TopResultsList(top, query, onOpen = openResult, onSeeAll = { vm.submit(it) })
                        }
                    } else if (currentResults != null) {
                        ResultsList(
                            results = currentResults,
                            query = query,
                            actions = actions,
                            onRetry = vm::retry,
                            onOpen = openResult,
                            paging = ResultsPaging(vm.hasMore, vm.loadMoreFailed, vm::loadMore),
                        )
                    }
                }
                typed -> suggestions?.let { top ->
                    TopResultsList(
                        top,
                        vm.queryState.text.toString().trim(),
                        onOpen = openResult,
                        onSeeAll = { type ->
                            vm.submit(type)
                            focusManager.clearFocus()
                        },
                    )
                }
                else -> IdleContent(
                    vm = vm,
                    container = container,
                    destinations = destinations,
                    languageKey = languageKey,
                    onSearchAgain = { query ->
                        vm.searchAgain(query)
                        focusManager.clearFocus()
                    },
                )
            }
        }
    }
}

/**
 * A song plays on its own and opens the full player; autoplay (`AutoplayRadio`) follows it with similar songs, as in
 * JioSaavn, rather than the other results. Anything else opens its page (or starts, for a station).
 */
private fun open(entity: MediaEntity, container: AppContainer, destinations: Destinations) {
    if (entity is Track) {
        container.playerConnection.play(listOf(entity), source = SEARCH_SOURCE)
        destinations.openPlayer()
    } else {
        destinations.open(entity)
    }
}

/**
 * The search field in its rounded container on the screen margin. Idle it shows a search icon and the hint; once in use
 * ([active]) the icon becomes Back, and there is a clear button while something is typed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
    vm: SearchViewModel,
    active: Boolean,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The input field wants a search bar state; this page's field is always "expanded" (it is simply there).
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    // No status bar padding: the app's scaffold already keeps every screen below the status bar.
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = screenMargin(), vertical = 8.dp),
        shape = SearchBarDefaults.inputFieldShape,
        color = SearchBarDefaults.colors().containerColor,
    ) {
        SearchBarDefaults.InputField(
            textFieldState = vm.queryState,
            searchBarState = searchBarState,
            onSearch = { onSearch() },
            modifier = modifier,
            placeholder = { Text("Songs, albums, artists, podcasts", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = {
                if (active) {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back") }
                } else {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = null)
                }
            },
            trailingIcon = {
                if (vm.queryState.text.isNotEmpty()) {
                    IconButton(onClick = onClear) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear") }
                }
            },
        )
    }
}

// --- Nothing typed ------------------------------------------------------------------------

/**
 * Recent Searches (from the library, shown at once), then Trending Searches and Browse (from JioSaavn, loading below
 * them). Each section is one [SectionSpacing] below the one before.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IdleContent(
    vm: SearchViewModel,
    container: AppContainer,
    destinations: Destinations,
    languageKey: String,
    onSearchAgain: (String) -> Unit,
) {
    val recent by vm.recentSearches.collectAsStateWithLifecycle()
    val home = viewModel<ResourceViewModel<SearchHome>>(
        key = "searchHome-$languageKey",
        factory = ResourceViewModel.factory {
            coroutineScope {
                val trending = async { container.jioSaavn.topSearches() }
                val channels = async { container.jioSaavn.browse() }
                searchHome(trending.await(), channels.await())
            }
        },
    )
    val homeState by home.state.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = SectionSpacing)) {
        if (recent.isNotEmpty()) {
            item(key = "recent-header") { RecentHeader(onClear = { confirmClear = true }) }
            items(recent, key = { "recent-$it" }) { query ->
                RecentSearchRow(query, onClick = { onSearchAgain(query) }, onRemove = { vm.removeRecent(query) })
            }
        }
        val sectionTop = if (recent.isNotEmpty()) SectionSpacing else 0.dp
        when (val state = homeState) {
            LoadState.Loading -> item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(top = sectionTop + 32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
            is LoadState.Failed -> item(key = "error") { ErrorMessage(state.error, onRetry = home::reload, Modifier.padding(top = sectionTop)) }
            is LoadState.Loaded -> {
                val trending = state.value.trending
                if (trending.isNotEmpty()) {
                    item(key = "trending-header") {
                        SectionHeader("Trending Searches", Modifier.padding(top = sectionTop))
                    }
                    // Index keys: JioSaavn can list an item twice.
                    itemsIndexed(trending, key = { index, _ -> "trending-$index" }) { _, entity ->
                        // Not a search the user ran, so it is not recorded.
                        EntityRow(entity, onClick = { open(entity, container, destinations) })
                    }
                }
                val channels = state.value.channels
                if (channels.isNotEmpty()) {
                    item(key = "browse") {
                        Column(
                            Modifier.padding(top = if (trending.isNotEmpty()) SectionSpacing else sectionTop),
                            verticalArrangement = Arrangement.spacedBy(HeaderToRow),
                        ) {
                            SectionHeader("Browse", onSeeAll = destinations.openBrowse)
                            ChannelGridPreview(channels, rows = BROWSE_ROWS, onOpen = { destinations.openChannel(it.id) })
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        // JioSaavn's own wording.
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Do you want to clear recent searches?") },
            text = { Text("This will clear all your recent searches!") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    vm.clearRecent()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

/** "Recent Searches" in the section title style, with "Clear" where a section's "See all" goes. */
@Composable
private fun RecentHeader(onClear: () -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = margin, end = margin - 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Recent Searches",
            style = MaterialTheme.typography.headlineSmallEmphasized,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClear) { Text("Clear", style = MaterialTheme.typography.labelLargeEmphasized) }
    }
}

/**
 * A recent search: the history icon on the margin, the query in Body Large, and a remove button whose 48 dp target
 * ends 4 dp from the edge. At least 64 dp tall (the button and 8 dp above and below), taller with larger text.
 */
@Composable
private fun RecentSearchRow(query: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val margin = screenMargin()
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = margin, end = margin - 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(painterResource(R.drawable.ic_history), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(query, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove $query", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// --- Top results (typing, and "All") ----------------------------------------------------------

/**
 * JioSaavn's top results: "Top Result" as a card, then each group under its name, [GROUP_SIZE] items at most, with "See
 * all" opening that filter (podcasts have none: JioSaavn has no paged podcast search).
 */
@Composable
private fun TopResultsList(
    results: TopResults,
    query: String,
    onOpen: (MediaEntity) -> Unit,
    onSeeAll: (SearchType) -> Unit,
) {
    if (results.isEmpty) {
        // JioSaavn's wording.
        EmptyMessage("No results found for “$query”")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = SectionSpacing)) {
        val top = results.top
        if (top != null) {
            item(key = "top") {
                Column {
                    SectionHeader("Top Result")
                    TopResultCard(top, onClick = { onOpen(top) })
                }
            }
        }
        results.groups.forEachIndexed { index, group ->
            groupItems(group, first = top == null && index == 0, onOpen = onOpen, onSeeAll = onSeeAll)
        }
    }
}

private fun LazyListScope.groupItems(
    group: SearchGroup,
    first: Boolean,
    onOpen: (MediaEntity) -> Unit,
    onSeeAll: (SearchType) -> Unit,
) {
    item(key = "group-${group.kind}") {
        val type = group.kind.searchType
        SectionHeader(
            group.kind.label(),
            Modifier.padding(top = if (first) 0.dp else SectionGap),
            onSeeAll = type?.let { { onSeeAll(it) } },
        )
    }
    items(group.items.take(GROUP_SIZE), key = { "group-${group.kind}-${it.id}" }) { entity ->
        EntityRow(entity, onClick = { onOpen(entity) })
    }
}

/** The top result: a Surface Container card on the margins, the picture (round for a person), the name and what it is. */
@Composable
private fun TopResultCard(entity: MediaEntity, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = screenMargin()),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Artwork(entity.imageUrl, size = 80.dp, shape = if (entity.isPerson()) CircleShape else MaterialTheme.shapes.medium)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entity.titleText(), style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    entity.subtitleText(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Any result as a list row: 56 dp artwork (round for a person), the title and the [subtitleText] line (all the main
 * artists for a song). The song in the player is the selected row.
 */
@Composable
private fun EntityRow(entity: MediaEntity, onClick: () -> Unit) {
    val nowPlaying = LocalNowPlaying.current
    ListRow(
        title = entity.titleText(),
        subtitle = entity.subtitleText(),
        onClick = onClick,
        selected = entity is Track && entity.id == nowPlaying.id,
        leading = {
            Artwork(entity.imageUrl, size = ListArtworkSize, shape = if (entity.isPerson()) CircleShape else MaterialTheme.shapes.small)
        },
    )
}

// --- Results ---------------------------------------------------------------------------------

/** All, then one chip per type, in JioSaavn's names. */
private val FILTERS: List<SearchType?> = listOf(null) + SearchType.entries

/** Material filter chips; the selected one shows a check. */
@Composable
private fun FilterChips(selected: SearchType?, onSelect: (SearchType?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = screenMargin()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(FILTERS, key = { it?.name ?: "all" }) { filter ->
            val isSelected = filter == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                label = { Text(filter?.label() ?: "All") },
                leadingIcon = if (isSelected) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/** Whether more results can load, whether the last try failed, and how to load them. */
private class ResultsPaging(val hasMore: Boolean, val failed: Boolean, val loadMore: () -> Unit)

/** One type's results, 20 at a time: the next page loads as the list nears its end. Songs have ⋮ for their options. */
@Composable
private fun ResultsList(
    results: LoadState<SearchPage>,
    query: String,
    actions: TrackActions,
    onRetry: () -> Unit,
    onOpen: (MediaEntity) -> Unit,
    paging: ResultsPaging,
) {
    LoadStateContent(results, onRetry = onRetry) { page ->
        if (page.items.isEmpty()) {
            EmptyMessage("No results found for “$query”")
            return@LoadStateContent
        }
        // A new search (another query or type) starts at the top of a fresh list.
        val listState = rememberSaveable(query, page.type, saver = LazyListState.Saver) { LazyListState() }
        if (paging.hasMore && !paging.failed) LoadMoreEffect(listState, paging.loadMore)
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(top = 8.dp, bottom = SectionSpacing)) {
            // No keys: JioSaavn can list an item twice.
            itemsIndexed(page.items) { _, entity ->
                if (entity is Track) {
                    TrackRow(entity, onClick = { onOpen(entity) }, actions = actions)
                } else {
                    EntityRow(entity, onClick = { onOpen(entity) })
                }
            }
            if (paging.hasMore) item(key = "loading-more") { LoadingMoreRow(paging.failed, paging.loadMore) }
        }
    }
}

private fun SearchType.label() = when (this) {
    SearchType.Songs -> "Songs"
    SearchType.Albums -> "Albums"
    SearchType.Artists -> "Artists"
    SearchType.Playlists -> "Playlists"
}

private fun SearchGroupKind.label() = when (this) {
    SearchGroupKind.Songs -> "Songs"
    SearchGroupKind.Albums -> "Albums"
    SearchGroupKind.Artists -> "Artists"
    SearchGroupKind.Playlists -> "Playlists"
    SearchGroupKind.Podcasts -> "Podcasts"
}
